package com.otectus.runicskills.common.inventory;

import com.otectus.runicskills.RunicSkills;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Quarantines unsupported saved counts before vanilla can discard an invalid stack. */
public final class StackDataRecovery {
    private StackDataRecovery() {}
    /** Exceptional overflow is an explicit operator-recovery export, never invisible perk storage. */
    public static Path exportCanceled(net.minecraft.world.entity.player.Player owner, net.minecraft.world.item.ItemStack stack) {
        CompoundTag record = new CompoundTag(); record.putUUID("Owner", owner.getUUID());
        record.put("Stack", stack.save(new CompoundTag())); record.putString("Reason", "canceled drop recovery queue full");
        Path root = owner.level().getServer().getServerDirectory().toPath();
        Path file = root.resolve("debug/runicskills-stack-recovery/canceled-" + java.util.UUID.randomUUID() + ".nbt");
        try { Files.createDirectories(file.getParent()); NbtIo.writeCompressed(record, file.toFile()); }
        catch (IOException failure) { throw new IllegalStateException("Unable to export canceled item ownership", failure); }
        RunicSkills.getLOGGER().error("Canceled item ownership exported for {} to {}", owner.getUUID(), file);
        owner.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.runicskills.pack_mule.exported"));
        return file;
    }
    /**
     * Quarantines a saved count this mod's own representation cannot carry, before vanilla's
     * catch-and-return-EMPTY can discard the record.
     *
     * <p>Only while Runic Skills owns the NBT representation. A count written by a foreign provider
     * is that provider's data in that provider's format: it is not corrupt because it is larger than
     * a Runic limit (reference document §4.4), and exporting a copy of every large stack a storage
     * mod legitimately wrote would be noise, not recovery. When the owner is unknown this mod also
     * stays out of the way — it neither validates nor rewrites, so nothing is lost either way.
     */
    /**
     * <p><b>Never throws.</b> This runs at the HEAD of {@code ItemStack.of}, which is outside
     * vanilla's catch-and-return-EMPTY block, and {@code ItemStack.of} is called from world
     * generation worker threads (structure templates load every chest, frame and entity item
     * through it), from chunk loading and from other mods with whatever tag they happen to hold —
     * including {@code null}, which vanilla answers with {@code EMPTY}. An exception here was an
     * uncaught crash on those threads where vanilla would have returned an empty stack. So every
     * failure is logged, with the complete SNBT when the file could not be written so the record
     * still survives in the log, and the load proceeds exactly as it would have without this mod.
     *
     * <p>Only a positive integer count above the representation's bound is quarantined. A zero or
     * negative integer count was never written by this mod (it writes an integer only above 127),
     * and vanilla reads it as an empty stack, so there is nothing of anybody's to preserve.
     *
     * <p>Thread-safe: concurrent loads of the same template race to the same file name, so the
     * record is written to a temporary file and moved into place, and each record is written at
     * most once per process.
     */
    public static Path preserveInvalid(CompoundTag tag) {
        if (tag == null) return null;
        StackRepresentationProvider provider;
        int count;
        String id;
        try {
            provider = StackRepresentationProvider.selected();
            if (!provider.ownsNbtCount()) return null;
            if (!tag.contains("Count", Tag.TAG_INT)) return null;
            id = tag.getString("id");
            if (id.isBlank() || id.equals("minecraft:air")) return null;
            count = tag.getInt("Count");
            if (count <= 0 || StackCapacityMath.representable(count, provider)) return null;
        } catch (RuntimeException failure) {
            RunicSkills.getLOGGER().warn("Could not inspect item NBT for an unsupported count; loading it unchanged", failure);
            return null;
        }
        String snbt = null;
        try {
            snbt = tag.toString();
            String hash = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(snbt.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            Path root = RunicSkills.server == null ? net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get()
                    : RunicSkills.server.getServerDirectory().toPath();
            Path path = root.resolve("debug/runicskills-stack-recovery/" + hash + ".nbt");
            // The first thread to claim a record writes it; concurrent loads of the same template
            // skip. A failed write releases the claim so a later load can try again.
            if (!Files.exists(path) && CLAIMED.add(hash)) {
                try {
                    Files.createDirectories(path.getParent());
                    Path temporary = Files.createTempFile(path.getParent(), hash, ".tmp");
                    try {
                        NbtIo.writeCompressed(tag, temporary.toFile());
                        try {
                            Files.move(temporary, path, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                        } catch (java.nio.file.AtomicMoveNotSupportedException noAtomicRename) {
                            Files.move(temporary, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        }
                    } finally {
                        Files.deleteIfExists(temporary);
                    }
                } catch (IOException | RuntimeException failure) {
                    CLAIMED.remove(hash);
                    throw failure;
                }
                RunicSkills.getLOGGER().error("Unsupported saved item count {} for {}; original NBT preserved at {}. Restore it with a compatible count format before deleting this recovery file.", count, id, path);
            }
            return path;
        } catch (IOException | java.security.NoSuchAlgorithmException | RuntimeException failure) {
            RunicSkills.getLOGGER().error("Unsupported saved item count {} for {} could not be written to disk ({}); "
                    + "the original NBT is preserved here instead: {}", count, id, failure.toString(),
                    snbt != null ? snbt : "<unprintable>");
            return null;
        }
    }

    /** Records this process has written or is writing; one entry per distinct preserved file. */
    private static final java.util.Set<String> CLAIMED = java.util.concurrent.ConcurrentHashMap.newKeySet();
}
