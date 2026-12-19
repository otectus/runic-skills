package com.otectus.runicskills.integration.lock;

import com.otectus.runicskills.config.models.LockItem;

import java.util.List;
import java.util.Locale;

/**
 * Pure classification and tiering rules for Deeper and Darker equipment.
 *
 * <p>Kept free of Minecraft/Forge linkage so progression ordering (Resonarium &lt; Netherite &lt;
 * Warden, Sonorous Staff magic requirements, and Soul Elytra matching vanilla Elytra's Dexterity
 * gate) can be unit-tested directly without bootstrapping registries.
 */
public final class DeeperDarkerLockRules {

    public static final int RESONARIUM_BASE = 16;
    public static final int DEFAULT_BASE = 16;
    public static final int SONOROUS_STAFF_MAGIC = 20;
    public static final int SONOROUS_STAFF_INT = 14;
    public static final int WARDEN_BASE = 26;
    public static final int SOUL_ELYTRA_DEXTERITY = 30;

    private DeeperDarkerLockRules() {
    }

    static int scaled(int base, float mult) {
        if (base <= 0) return 0;
        return Math.max(2, Math.round(base * mult));
    }

    /** Returns the reference-32 base level for a {@code deeperdarker} registry path. */
    public static int tierBaseForPath(String path) {
        String p = path == null ? "" : path.toLowerCase(Locale.ROOT);
        if ("soul_elytra".equals(p)) return SOUL_ELYTRA_DEXTERITY;
        if ("sonorous_staff".equals(p)) return SONOROUS_STAFF_MAGIC;
        if (p.startsWith("warden_") || p.contains("warden")) return WARDEN_BASE;
        if (p.startsWith("resonarium_") || p.contains("resonarium")) return RESONARIUM_BASE;
        return DEFAULT_BASE;
    }

    /**
     * Resolves explicit/non-standard {@code deeperdarker} items before falling back to
     * {@link LockGen#classifyGear}:
     * <ul>
     *   <li>{@code List.of()} — non-gear materials/ingredients (never locked)</li>
     *   <li>non-empty list — special item lock ({@code soul_elytra}, {@code sonorous_staff})</li>
     *   <li>{@code null} — delegate to {@link LockGen#classifyGear} with {@link #tierBaseForPath}</li>
     * </ul>
     */
    public static List<LockItem.Skill> classifySpecial(String path, float mult) {
        String p = path == null ? "" : path.toLowerCase(Locale.ROOT);
        if ("soul_elytra".equals(p)) {
            int dex = scaled(SOUL_ELYTRA_DEXTERITY, mult);
            return dex >= 2 ? List.of(new LockItem.Skill("dexterity", dex)) : List.of();
        }
        if ("sonorous_staff".equals(p)) {
            int magic = scaled(SONOROUS_STAFF_MAGIC, mult);
            int intelligence = scaled(SONOROUS_STAFF_INT, mult);
            java.util.ArrayList<LockItem.Skill> out = new java.util.ArrayList<>(2);
            if (magic >= 2) out.add(new LockItem.Skill("magic", magic));
            if (intelligence >= 2) out.add(new LockItem.Skill("intelligence", intelligence));
            return List.copyOf(out);
        }
        if (p.endsWith("_plate") || p.endsWith("_carapace") || p.contains("smithing_template")) {
            return List.of();
        }
        return null;
    }

    /**
     * Derives the Ice &amp; Fire / Epic Knights Ice &amp; Fire base lock level from an item's registry
     * path. Extracted here so family ordering can be unit-tested without loading Forge registries.
     */
    public static int iceFireFamilyBase(String path) {
        String p = path == null ? "" : path.toLowerCase(Locale.ROOT);
        if (p.contains("dragonsteel")) return 28;
        if (p.contains("dragonbone") || p.contains("dragon_fire")
                || p.contains("dragon_ice") || p.contains("dragon_lightning")) return 22;
        if (p.contains("deathworm")) return 16;
        if (p.contains("myrmex") && p.contains("venom")) return 16;
        if (p.contains("myrmex")) return 14;
        if (p.contains("cockatrice") || p.contains("stymphalian") || p.contains("amphithere")
                || p.contains("siren") || p.contains("gorgon") || p.contains("pixie")) return 14;
        if (p.contains("troll")) return 12;
        if (p.contains("hippogryph") || p.contains("hippocampus")) return 10;
        if (p.contains("dragon")) return 20;
        return 12;
    }
}
