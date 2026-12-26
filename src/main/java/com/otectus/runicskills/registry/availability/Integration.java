package com.otectus.runicskills.registry.availability;

import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.CulinaryIntegration;
import com.otectus.runicskills.integration.EpicFightPresence;
import com.otectus.runicskills.integration.ImmersivePresence;
import com.otectus.runicskills.integration.ParCoolPresence;
import com.otectus.runicskills.integration.immersive.ImmersiveCompatibilityStatus;
import com.otectus.runicskills.registry.availability.FeatureAvailability.Reason;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

/**
 * Every optional mod a Runic Skills feature can depend on, and whether it is usable right now.
 *
 * <p>"Usable" is four questions, asked in the order a player would want the answer: is the mod
 * installed, is it a version this release supports, did our integration start, and is the
 * integration switched on. The switch is read live, so turning an integration off takes effect
 * without a restart; everything else is fixed for the life of the process.
 *
 * <p>Nothing here names a class of an optional mod. The three helpers that inspect mod archives
 * ({@code ParCoolPresence}, {@code EpicFightPresence}, {@code ImmersivePresence}) read bytes or mod
 * ids only.
 */
public enum Integration {
    IRONS_SPELLBOOKS("Iron's Spells 'n Spellbooks", "enableIronsSpellbooksIntegration",
            c -> c.enableIronsSpellbooksIntegration, "irons_spellbooks"),
    ARS_NOUVEAU("Ars Nouveau", "enableArsNouveauIntegration", c -> c.enableArsNouveauIntegration, "ars_nouveau"),
    APOTHEOSIS("Apotheosis", "enableApotheosisIntegration", c -> c.enableApotheosisIntegration, "apotheosis"),
    APOTHIC_ATTRIBUTES("Apothic Attributes", "enableApotheosisIntegration", c -> c.enableApotheosisIntegration,
            "attributeslib"),
    ICE_AND_FIRE("Ice and Fire", "enableIceAndFireIntegration", c -> c.enableIceAndFireIntegration, "iceandfire"),
    CATACLYSM("L_Ender's Cataclysm", null, null, "cataclysm"),
    MOWZIES_MOBS("Mowzie's Mobs", null, null, "mowziesmobs"),
    CULINARY("Farmer's Delight or another culinary mod", "enableCulinaryIntegration",
            c -> c.enableCulinaryIntegration) {
        @Override
        public boolean installed() {
            return CulinaryIntegration.isAnyLoaded();
        }
    },
    STARCATCHER("Starcatcher", "enableStarcatcherIntegration", c -> c.enableStarcatcherIntegration, "starcatcher"),
    OVERGEARED("Overgeared", "enableOvergearedIntegration", c -> c.enableOvergearedIntegration, "overgeared"),
    SAMURAI_DYNASTY("Samurai Dynasty", null, null, "samurai_dynasty"),
    NICHIRIN_DYNASTY("Nichirin Dynasty", null, null, "nichirin_dynasty"),
    SAINTS_DRAGONS("Saint's Dragons", null, null, "saintsdragons"),
    FANTASY_ARMOR("Fantasy Armor", null, null, "fantasy_armor"),
    LOCKS("Locks Reforged", null, null, "locks"),
    SIEGE_MACHINES("Medieval Siege Machines", null, null, "siegemachines"),
    MINECOLONIES("MineColonies", null, null, "minecolonies"),
    SPARTAN_WEAPONRY("Spartan Weaponry", "enableSpartanIntegration", c -> c.enableSpartanIntegration,
            "spartanweaponry"),
    BETTER_COMBAT("Better Combat", null, null, "bettercombat"),
    EPIC_FIGHT("Epic Fight", "enableEpicFightIntegration", c -> c.enableEpicFightIntegration, "epicfight") {
        @Override
        protected boolean supportedVersion() {
            return EpicFightPresence.isSupported();
        }
    },
    PARCOOL("ParCool!", "enableParCoolIntegration", c -> c.enableParCoolIntegration, "parcool") {
        @Override
        protected boolean supportedVersion() {
            return ParCoolPresence.isSupported();
        }
    },
    TCONSTRUCT("Tinkers' Construct", "enableTConstructIntegration", c -> c.enableTConstructIntegration, "tconstruct"),
    TC_INTEGRATIONS("Tinkers' Construct Integrations", "enableTcIntegrationsIntegration",
            c -> c.enableTcIntegrationsIntegration, "tcintegrations"),
    TC_LEVELLING("Tinkers' Levelling Addon", "enableTinkersLevellingIntegration",
            c -> c.enableTinkersLevellingIntegration, "tinkerslevellingaddon"),
    TC_DELIGHT("Tinkers' Delight", "enableTinkersDelightIntegration", c -> c.enableTinkersDelightIntegration,
            "tinkers_delight"),
    TC_ADVANCED("Tinkers' Advanced", "enableTinkersAdvancedIntegration", c -> c.enableTinkersAdvancedIntegration,
            "tinkers_advanced"),
    TC_THINKING("Tinkers' Thinking", "enableTinkersThinkingIntegration", c -> c.enableTinkersThinkingIntegration,
            "tinkers_thinking"),
    TC_JEWELRY("Tinkers' Jewelry", "enableTinkersJewelryIntegration", c -> c.enableTinkersJewelryIntegration,
            "tinkersjewelry"),
    IMMERSIVE_SMITHING("Immersive Smithing", "enableImmersiveSmithingIntegration",
            c -> c.enableImmersiveSmithingIntegration, ImmersivePresence.SMITHING),
    IMMERSIVE_TANNING("Immersive Tanning", "enableImmersiveTanningIntegration",
            c -> c.enableImmersiveTanningIntegration, ImmersivePresence.TANNING),
    IMMERSIVE_ENCHANTING("Immersive Enchanting", "enableImmersiveEnchantingIntegration",
            c -> c.enableImmersiveEnchantingIntegration, ImmersivePresence.ENCHANTING),
    IMMERSIVE_JEWELRY("Immersive Jewelry", "enableImmersiveJewelryIntegration",
            c -> c.enableImmersiveJewelryIntegration, ImmersivePresence.JEWELRY),
    IMMERSIVE_APOTHEOSIS("Immersive Apotheosis", "enableImmersiveApotheosisIntegration",
            c -> c.enableImmersiveApotheosisIntegration, ImmersivePresence.APOTHEOSIS),
    SIMPLY_SWORDS("Simply Swords", null, null, "simplyswords"),
    SIMPLY_MORE("Simply More", null, null, "simplymore"),
    TRAVELOPTICS("T.O Magic 'n Extras", null, null, "traveloptics"),
    TIDE("Tide", null, null, "tide");

    private final String displayName;
    @Nullable private final String switchKey;
    @Nullable private final Predicate<HandlerCommonConfig> enabled;
    private final List<String> modIds;

    private final FeatureAvailability missing;
    private final FeatureAvailability unsupported;
    private final FeatureAvailability failed;
    private final FeatureAvailability switchedOff;
    private final FeatureAvailability hookMissing;

    Integration(String displayName, @Nullable String switchKey, @Nullable Predicate<HandlerCommonConfig> enabled,
                String... modIds) {
        this.displayName = displayName;
        this.switchKey = switchKey;
        this.enabled = enabled;
        this.modIds = List.of(modIds);
        this.missing = FeatureAvailability.unavailable(Reason.MISSING_MOD, displayName);
        this.unsupported = FeatureAvailability.unavailable(Reason.UNSUPPORTED_VERSION, displayName);
        this.failed = FeatureAvailability.unavailable(Reason.INTEGRATION_FAILED, displayName);
        this.switchedOff = FeatureAvailability.unavailable(Reason.INTEGRATION_DISABLED, displayName);
        this.hookMissing = FeatureAvailability.unavailable(Reason.CAPABILITY_MISSING, displayName);
    }

    /** The mod's own name. A proper noun, so it is never translated. */
    public String displayName() {
        return displayName;
    }

    /** The config field that switches the integration off, or {@code null} if there is none. */
    @Nullable
    public String switchKey() {
        return switchKey;
    }

    /** The integration works, but not the particular hook a feature needs. */
    FeatureAvailability hookMissing() {
        return hookMissing;
    }

    /** This build of the mod is not one the feature was verified against. */
    FeatureAvailability unsupported() {
        return unsupported;
    }

    /** The mod ids that provide it. Empty when a config list decides (the culinary mods). */
    public List<String> modIds() {
        return modIds;
    }

    public boolean installed() {
        ModList mods = ModList.get();
        if (mods == null) return false;
        for (String id : modIds) {
            if (mods.isLoaded(id)) return true;
        }
        return false;
    }

    /** Whether the installed build is one this release can drive. Most floors are enforced by the loader. */
    protected boolean supportedVersion() {
        return true;
    }

    private boolean startFailed() {
        for (String id : modIds) {
            if (IntegrationHealth.hasFailed(id)) return true;
        }
        if (modIds.isEmpty() && IntegrationHealth.hasFailed(name().toLowerCase(java.util.Locale.ROOT))) return true;
        // The Immersive bootstraps publish a row; an installed mod without an active one never started.
        return !modIds.isEmpty() && ImmersivePresence.ALL.contains(modIds.get(0))
                && ImmersiveCompatibilityStatus.row(modIds.get(0)).state() == ImmersiveCompatibilityStatus.State.FAILED;
    }

    /** What stops the integration from being usable, or {@code null} when nothing does. */
    @Nullable
    public FeatureAvailability problem() {
        FeatureAvailability structural = structuralProblem();
        if (structural != null) return structural;
        return enabled == null || enabled.test(HandlerCommonConfig.HANDLER.instance()) ? null : switchedOff;
    }

    /** The part of {@link #problem()} that cannot change while the game runs. */
    @Nullable
    private FeatureAvailability structuralProblem() {
        if (!installed()) return missing;
        if (!supportedVersion()) return unsupported;
        return startFailed() ? failed : null;
    }

    /** Whether the installed build can be driven at all, whatever the config says. */
    public boolean loadable() {
        return structuralProblem() == null;
    }

    public boolean usable() {
        return problem() == null;
    }
}
