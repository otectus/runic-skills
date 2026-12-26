package com.otectus.runicskills.registry.availability;

import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.CulinaryIntegration;
import com.otectus.runicskills.integration.EpicFightPresence;
import com.otectus.runicskills.integration.OmittedIntegrations;
import com.otectus.runicskills.integration.ParCoolPresence;
import com.otectus.runicskills.registry.availability.FeatureAvailability.Reason;
import net.neoforged.fml.ModList;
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
 * <p>An integration this edition omits ({@link OmittedIntegrations}) stays in the list so that the
 * features which need it can say so. It is never usable, even when a jar with the same mod id is
 * installed, because no adapter for it is in this jar.
 *
 * <p>Nothing here names a class of an optional mod. The two helpers that inspect mod archives
 * ({@code ParCoolPresence}, {@code EpicFightPresence}) read bytes only.
 */
public enum Integration {
    IRONS_SPELLBOOKS("Iron's Spells 'n Spellbooks", "enableIronsSpellbooksIntegration",
            c -> c.enableIronsSpellbooksIntegration, "irons_spellbooks"),
    ARS_NOUVEAU("Ars Nouveau", "enableArsNouveauIntegration", c -> c.enableArsNouveauIntegration, "ars_nouveau"),
    APOTHEOSIS("Apotheosis", "enableApotheosisIntegration", c -> c.enableApotheosisIntegration, "apotheosis"),
    APOTHIC_ATTRIBUTES("Apothic Attributes", "enableApotheosisIntegration", c -> c.enableApotheosisIntegration,
            "apothic_attributes"),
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
    SAMURAI_DYNASTY("Epic Samurais", null, null, "samurai_dynasty"),
    NICHIRIN_DYNASTY("Nichirin Dynasty", null, null, "nichirin_dynasty"),
    SAINTS_DRAGONS("Saint's Dragons", null, null, "saintsdragons"),
    FANTASY_ARMOR("Fantasy Armor", null, null, "fantasy_armor"),
    LOCKS("Locks Reforged", null, null, "locks"),
    SIEGE_MACHINES("Medieval Siege Machines", null, null, "siegemachines"),
    MINECOLONIES("MineColonies", null, null, "minecolonies"),
    SPARTAN_WEAPONRY("Spartan Weaponry", "enableSpartanIntegration", c -> c.enableSpartanIntegration,
            "spartan_weaponry_unofficial"),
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
            c -> c.enableImmersiveSmithingIntegration, "immersive_smithing"),
    IMMERSIVE_TANNING("Immersive Tanning", "enableImmersiveTanningIntegration",
            c -> c.enableImmersiveTanningIntegration, "immersive_tanning"),
    IMMERSIVE_ENCHANTING("Immersive Enchanting", "enableImmersiveEnchantingIntegration",
            c -> c.enableImmersiveEnchantingIntegration, "immersive_enchanting"),
    IMMERSIVE_JEWELRY("Immersive Jewelry", "enableImmersiveJewelryIntegration",
            c -> c.enableImmersiveJewelryIntegration, "immersive_jewelry"),
    IMMERSIVE_APOTHEOSIS("Immersive Apotheosis", "enableImmersiveApotheosisIntegration",
            c -> c.enableImmersiveApotheosisIntegration, "immersive_apotheosis"),
    SIMPLY_SWORDS("Simply Swords", null, null, "simplyswords"),
    SIMPLY_MORE("Simply More", null, null, "simplymore"),
    TRAVELOPTICS("T.O Magic 'n Extras", null, null, "traveloptics"),
    TIDE("Tide", null, null, "tide");

    private final String displayName;
    @Nullable private final String switchKey;
    @Nullable private final Predicate<HandlerCommonConfig> enabled;
    private final List<String> modIds;

    /** The integration is not part of this edition; {@code null} when it is. */
    @Nullable private final FeatureAvailability omitted;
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
        this.omitted = this.modIds.stream().anyMatch(id -> OmittedIntegrations.ownerOfMod(id).isPresent())
                ? FeatureAvailability.unavailable(Reason.NOT_ON_THIS_PLATFORM, displayName) : null;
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
        return modIds.isEmpty() && IntegrationHealth.hasFailed(name().toLowerCase(java.util.Locale.ROOT));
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
        if (omitted != null) return omitted;
        if (!installed()) return missing;
        if (!supportedVersion()) return unsupported;
        return startFailed() ? failed : null;
    }

    /** Whether this edition leaves the integration out. */
    public boolean omittedHere() {
        return omitted != null;
    }

    /** Whether the installed build can be driven at all, whatever the config says. */
    public boolean loadable() {
        return structuralProblem() == null;
    }

    public boolean usable() {
        return problem() == null;
    }
}
