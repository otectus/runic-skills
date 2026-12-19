package com.otectus.runicskills.common.migration;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.registry.RegistryCapabilities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Imports what a Forge 1.20.1 save stored for Runic Skills into this edition's storage, once.
 *
 * <p><b>What Forge wrote.</b> Player progression lived in the capability compound,
 * {@code ForgeCaps["runicskills:skills"]}, and a handful of flags and records in the entity's
 * persistent data, {@code ForgeData} (some of them under {@code ForgeData.PlayerPersisted}).
 * NeoForge 1.21.1 reads neither: attachments come from {@code neoforge:attachments} and persistent data
 * from {@code NeoForgeData}. Minecraft's data fixer converts the vanilla parts of a 1.20.1 entity when
 * a world is upgraded and leaves unknown keys, these two included, in place, so they reach
 * {@link Entity#load} unchanged, and a save writes them away for good. This runs at the end of that
 * load (from {@code MixEntityLegacyImport}).
 *
 * <p><b>Rules.</b>
 * <ul>
 *   <li>A NeoForge record always wins. Progression is imported only when the entity's
 *       {@code neoforge:attachments} has no {@code runicskills:skills}, and a persistent-data key only
 *       when {@code NeoForgeData} does not already hold it.</li>
 *   <li>Only Runic-owned data moves: the capability by its id, and persistent-data keys this mod
 *       wrote on the Forge line ({@link #isRunicKey}). Another mod's {@code ForgeData} keys are left
 *       to that mod.</li>
 *   <li>Values are copied as written. The progression compound goes through
 *       {@link SkillCapability}'s own reader, which migrates its schema version and sanitizes ranges,
 *       exactly as it does for a NeoForge save; Pack Mule recovery records stay in the Forge item
 *       format, which {@code RunicStackCodec.load} converts through Minecraft's data fixer when the
 *       record is replayed.</li>
 *   <li>The import is idempotent. The first save after it writes the NeoForge records and drops the
 *       Forge ones; until then, a repeated load finds the NeoForge state already present and copies
 *       nothing over it. {@link #MARKER} records what was imported, for support.</li>
 * </ul>
 */
public final class LegacyForgeImport {
    public static final String FORGE_CAPS = "ForgeCaps";
    public static final String FORGE_DATA = "ForgeData";
    /** The Forge capability id, which is also this edition's attachment id. */
    public static final String SKILLS_ID = RunicSkills.MOD_ID + ":skills";
    /** Written into the player's persistent data on the load that imported something. */
    public static final String MARKER = RunicSkills.MOD_ID + ":forge_import";
    public static final int MARKER_VERSION = 1;

    /**
     * The persistent-data keys the Forge line wrote without the {@code runicskills} prefix. Every
     * other Runic key starts with it. {@code rs_veinmining} is deliberately absent: it is a
     * re-entrancy guard set and cleared within one call, and a stale {@code true} would switch Vein
     * Miner off for good.
     */
    static final Set<String> UNPREFIXED_KEYS = Set.of(
            "rs_attr_migration_version", "rs_attr_transient_migrated",
            "rs_arrow_damage_applied", "rs_ricochet", "rs_multishot", "rs_dualcast",
            "rs_arcane_echo_phantom", "rs_cascade_extra", "rs_shield_wall_panel");

    private LegacyForgeImport() {}

    /** What one load imported. */
    public record Result(boolean progression, List<String> dataKeys) {
        public static final Result NONE = new Result(false, List.of());

        public boolean imported() {
            return progression || !dataKeys.isEmpty();
        }
    }

    /** Whether a Forge-line persistent-data key belongs to this mod. */
    public static boolean isRunicKey(String key) {
        return key.startsWith(RunicSkills.MOD_ID) || UNPREFIXED_KEYS.contains(key);
    }

    /** Called at the end of {@link Entity#load}, with the compound it read. */
    public static Result apply(Entity entity, CompoundTag saved) {
        boolean hasCaps = saved.contains(FORGE_CAPS, Tag.TAG_COMPOUND);
        boolean hasData = saved.contains(FORGE_DATA, Tag.TAG_COMPOUND);
        if (!hasCaps && !hasData) return Result.NONE;

        boolean progression = false;
        if (hasCaps && entity instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            progression = importProgression(player, saved);
        }
        List<String> keys = hasData ? importData(entity, saved.getCompound(FORGE_DATA)) : List.of();
        Result result = new Result(progression, keys);
        if (result.imported() && entity instanceof Player player) {
            mark(player, result);
            RunicSkills.getLOGGER().info("Imported Forge 1.20.1 Runic Skills data for {}: progression={}, keys={}",
                    player.getGameProfile().getName(), progression, keys);
        }
        return result;
    }

    private static boolean importProgression(ServerPlayer player, CompoundTag saved) {
        CompoundTag caps = saved.getCompound(FORGE_CAPS);
        if (!caps.contains(SKILLS_ID, Tag.TAG_COMPOUND)) return false;
        CompoundTag attachments = saved.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
        if (attachments.contains(SKILLS_ID)) return false;
        SkillCapability capability = player.getData(RegistryCapabilities.SKILL);
        capability.deserializeNBT(player.registryAccess(), caps.getCompound(SKILLS_ID).copy());
        return true;
    }

    private static List<String> importData(Entity entity, CompoundTag forgeData) {
        List<String> imported = new ArrayList<>();
        CompoundTag current = entity.getPersistentData();
        for (String key : forgeData.getAllKeys()) {
            if (key.equals(Player.PERSISTED_NBT_TAG) || !isRunicKey(key) || current.contains(key)) continue;
            Tag value = forgeData.get(key);
            if (value == null) continue;
            current.put(key, value.copy());
            imported.add(key);
        }
        if (forgeData.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) {
            CompoundTag forgePersisted = forgeData.getCompound(Player.PERSISTED_NBT_TAG);
            CompoundTag persisted = current.getCompound(Player.PERSISTED_NBT_TAG);
            boolean changed = false;
            for (String key : forgePersisted.getAllKeys()) {
                if (!isRunicKey(key) || persisted.contains(key)) continue;
                Tag value = forgePersisted.get(key);
                if (value == null) continue;
                persisted.put(key, value.copy());
                imported.add(Player.PERSISTED_NBT_TAG + "/" + key);
                changed = true;
            }
            if (changed) current.put(Player.PERSISTED_NBT_TAG, persisted);
        }
        return imported;
    }

    private static void mark(Player player, Result result) {
        CompoundTag data = player.getPersistentData();
        if (data.contains(MARKER, Tag.TAG_COMPOUND)) return;
        CompoundTag marker = new CompoundTag();
        marker.putInt("version", MARKER_VERSION);
        marker.putString("from", "forge-1.20.1");
        marker.putBoolean("progression", result.progression());
        ListTag keys = new ListTag();
        for (String key : result.dataKeys()) keys.add(StringTag.valueOf(key));
        marker.put("keys", keys);
        data.put(MARKER, marker);
    }
}
