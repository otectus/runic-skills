package com.otectus.runicskills.common.inventory;

import com.otectus.runicskills.RunicSkills;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Quarantines unsupported saved counts and durably exports overflow/unresolved recovery records. */
public final class StackDataRecovery {
    private static final long WARNING_COOLDOWN_NANOS = 30_000_000_000L; // 30s rate limit for repeated warnings
    private static final AtomicLong LAST_EXPORT_WARNING_NANOS = new AtomicLong(0L);

    /** Records this process has written or is writing; one entry per distinct preserved file. */
    private static final Set<String> CLAIMED = ConcurrentHashMap.newKeySet();

    private StackDataRecovery() {}

    /** Exceptional overflow is an explicit operator-recovery export, never invisible perk storage. */
    public static Path exportCanceled(Player owner, ItemStack stack) {
        CompoundTag record = new CompoundTag();
        record.putUUID("Owner", owner.getUUID());
        record.put("Stack", stack.save(new CompoundTag()));
        record.putString("Reason", "canceled drop recovery queue full");
        record.putLong("Timestamp", System.currentTimeMillis());
        Path file = recoveryDirectory(owner).resolve("canceled-" + UUID.randomUUID() + ".nbt");
        writeAtomic(record, file, "Unable to export canceled item ownership");
        RunicSkills.getLOGGER().error("Canceled item ownership exported for {} to {}", owner.getUUID(), file);
        owner.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.runicskills.pack_mule.exported"));
        return file;
    }

    /**
     * Durably exports an unresolved recovery record when the in-NBT unresolved list reaches its
     * cap. Callers must only omit the entry from player NBT after this call returns normally.
     */
    public static Path exportUnresolved(Player owner, CompoundTag wrappedRecord) {
        Path file = recoveryDirectory(owner).resolve("unresolved-" + owner.getUUID() + "-" + UUID.randomUUID() + ".nbt");
        writeAtomic(wrappedRecord, file, "Unable to export unresolved recovery record");
        if (shouldEmitRateLimitedWarning()) {
            RunicSkills.getLOGGER().error("Unresolved Pack Mule recovery record exported for {} to {}", owner.getUUID(), file);
        }
        return file;
    }

    /**
     * Quarantines a saved count this mod's own representation cannot carry, before vanilla's
     * catch-and-return-EMPTY can discard the record.
     *
     * <p>Only while Runic Skills owns save-count writes. Never throws.
     */
    public static Path preserveInvalid(CompoundTag tag) {
        if (tag == null) return null;
        StackRepresentationProvider.Decision decision;
        int count;
        String id;
        try {
            decision = StackRepresentationProvider.decision();
            if (!decision.ownsSaveCountWrites()) return null;
            boolean hasBig = tag.contains("BigCount", Tag.TAG_INT);
            boolean hasInt = tag.contains("Count", Tag.TAG_INT);
            if (!hasBig && !hasInt) return null;
            id = tag.getString("id");
            if (id.isBlank() || id.equals("minecraft:air")) return null;
            count = hasBig && tag.getInt("BigCount") > 0 ? tag.getInt("BigCount") : tag.getInt("Count");
            if (count <= 0 || StackCapacityMath.representable(count, decision)) return null;
        } catch (RuntimeException failure) {
            RunicSkills.getLOGGER().warn("Could not inspect item NBT for an unsupported count; loading it unchanged", failure);
            return null;
        }
        return preserveTagged(tag, "", "Unsupported saved item count " + count + " for " + id);
    }

    /**
     * Preserves an ambiguous or conflicting saved record verbatim without throwing so operators
     * can inspect and recover it.
     */
    public static Path preserveAmbiguous(CompoundTag tag, String reason) {
        if (tag == null) return null;
        String id = tag.getString("id");
        return preserveTagged(tag, "ambiguous-", "Ambiguous saved item record for "
                + (id.isBlank() ? "<unknown>" : id) + " (" + reason + ")");
    }

    static boolean shouldEmitRateLimitedWarning() {
        long now = System.nanoTime();
        long prev = LAST_EXPORT_WARNING_NANOS.get();
        if (prev != 0L && now - prev < WARNING_COOLDOWN_NANOS) return false;
        return LAST_EXPORT_WARNING_NANOS.compareAndSet(prev, now);
    }

    private static Path preserveTagged(CompoundTag tag, String prefix, String description) {
        String snbt = null;
        try {
            snbt = tag.toString();
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(snbt.getBytes(StandardCharsets.UTF_8)));
            String claimKey = prefix + hash;
            Path path = recoveryDirectory(null).resolve(prefix + hash + ".nbt").toAbsolutePath();
            if (!Files.exists(path) && CLAIMED.add(claimKey)) {
                try {
                    writeAtomic(tag, path, "Unable to preserve stack record");
                } catch (RuntimeException failure) {
                    CLAIMED.remove(claimKey);
                    throw failure;
                }
                RunicSkills.getLOGGER().error("{}; original NBT preserved at {}. Restore it with a compatible count format before deleting this recovery file.",
                        description, path);
            }
            return path;
        } catch (NoSuchAlgorithmException | RuntimeException failure) {
            if (shouldEmitRateLimitedWarning()) {
                RunicSkills.getLOGGER().error("{} could not be written to disk ({}); original NBT preserved in log: {}",
                        description, failure.toString(), snbt != null ? snbt : "<unprintable>");
            }
            return null;
        }
    }

    private static Path recoveryDirectory(Player owner) {
        Path root;
        if (owner != null && owner.level() != null && owner.level().getServer() != null) {
            root = owner.level().getServer().getServerDirectory().toPath();
        } else if (RunicSkills.server != null) {
            root = RunicSkills.server.getServerDirectory().toPath();
        } else {
            root = FMLPaths.GAMEDIR.get();
        }
        return root.resolve("debug/runicskills-stack-recovery");
    }

    private static void writeAtomic(CompoundTag record, Path target, String errorMessage) {
        try {
            Files.createDirectories(target.getParent());
            Path temporary = Files.createTempFile(target.getParent(), target.getFileName().toString(), ".tmp");
            try {
                NbtIo.writeCompressed(record, temporary.toFile());
                try {
                    Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException noAtomicRename) {
                    Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException failure) {
            throw new IllegalStateException(errorMessage, failure);
        }
    }
}
