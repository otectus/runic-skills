package com.otectus.runicskills.integration;

import java.util.List;
import java.util.Optional;

/**
 * Integrations the Forge 1.20.1 line ships that this NeoForge 1.21.1 edition deliberately omits.
 *
 * <p>Each one's target has no usable NeoForge 1.21.1 release (checked 2026-11-12; the reasons are below
 * and in {@code compat/neoforge-1.21.1.json}). Omitting means: none of its adapters, mixins, payloads
 * or GameTests are in this jar, and nothing it owned can become active, even if a jar with the same mod
 * id is installed, because an adapter written against the Forge target would be guessing at whatever
 * that jar is.
 *
 * <p>What stays is the data. Perk and Power ids the family registered unconditionally on Forge are
 * still registered here, so saves, loadouts and configuration keep resolving; they are reported as
 * {@code PowerEligibility.Reason.OMITTED_INTEGRATION}, cost no budget, and cannot be equipped or
 * bought. Ids the family registered only while its mod was present are absent here exactly as on a
 * Forge install without that mod, and their saved ranks are kept in the player's retained data.
 */
public final class OmittedIntegrations {
    private OmittedIntegrations() {}

    public record Family(String id, String displayName, List<String> modIds, List<String> contentPrefixes, String reason) {
        public boolean owns(String contentId) {
            if (contentId == null) return false;
            String path = contentId.contains(":") ? contentId.substring(contentId.indexOf(':') + 1) : contentId;
            for (String prefix : contentPrefixes) {
                if (path.startsWith(prefix)) return true;
            }
            return false;
        }
    }

    public static final Family TINKERS = new Family("tconstruct", "Tinkers' Construct",
            List.of("tconstruct", "tcintegrations", "tinkerslevellingaddon", "tinkers_delight", "tinkers_advanced",
                    "etstlib", "tinkers_thinking", "tinkersjewelry", "tinkers_katanas"),
            List.of("tc_"),
            "Tinkers' Construct has no NeoForge 1.21.1 release (the Mantle 1.21.1 alpha alone does not make it "
                    + "available), so this edition omits the Tinkers' integration and its add-on bindings.");

    public static final Family IMMERSIVE = new Family("immersive", "Immersive series",
            List.of("immersive_smithing", "immersive_tanning", "immersive_jewelry", "immersive_enchanting",
                    "immersive_apotheosis"),
            List.of("ims_", "imt_", "imj_", "ime_", "ima_"),
            "The Immersive series (Smithing, Tanning, Jewelry, Enchanting, Apotheosis) has no NeoForge 1.21.1 "
                    + "release, so this edition omits its integration.");

    public static final Family TOM = new Family("tom", "T.O. Magic 'n Extras",
            List.of("traveloptics"),
            List.of("tom_"),
            "T.O. Magic 'n Extras' only NeoForge 1.21.1 file is an upstream alpha labelled \"DEPRECATED DONT USE\" "
                    + "with substantial content missing, so this edition omits the integration written for 6.3.0.");

    // The targets below were checked for an applicable NeoForge 1.21.1 file of the identified original
    // project and none was established (2026-11-12). Their adapters are API-free and decided by mod
    // presence, so on this edition they report absent through the constants below instead: a different
    // mod reusing one of these ids must not activate an adapter written against the original.
    // Perks those adapters registered only while their mod was present are therefore absent, as on a
    // Forge install without the mod, and saved ranks stay in the player's retained data.

    public static final Family SAINTS_DRAGONS = new Family("saintsdragons", "Saints' Dragons",
            List.of("saintsdragons"), List.of(),
            "Saints' Dragons has no NeoForge 1.21.1 release, so its native adapter and its Starcatcher data fix are omitted.");

    public static final Family JEWELCRAFT = new Family("jewelcraft", "Jewelcraft",
            List.of("jewelcraft"), List.of(),
            "Jewelcraft (Jusey1) has no NeoForge 1.21.1 release; similarly named jewellery mods are different projects.");

    public static final Family STALWART_DUNGEONS = new Family("stalwart_dungeons", "Stalwart Dungeons",
            List.of("stalwart_dungeons"), List.of(),
            "Stalwart Dungeons has no NeoForge 1.21.1 release, so its gear table and perks are omitted.");

    public static final Family MORE_VANILLA_ARMOR = new Family("morevanillaarmor", "MoreVanillaArmor",
            List.of("morevanillaarmor"), List.of(),
            "MoreVanillaArmor (MelanX) has no NeoForge 1.21.1 release; the MoreVanillaTools half of that adapter is kept.");

    public static final Family SPARTAN_ADDONS = new Family("spartan_addons", "Spartan Weaponry add-ons",
            List.of("spartanshields", "spartanfire", "spartancataclysm"), List.of(),
            "Spartan Shields, Spartan Weaponry: Ice and Fire and SpartanCataclysm have no established NeoForge 1.21.1 "
                    + "builds; a base Spartan Weaponry port does not establish its add-ons.");

    public static final Family JET_AND_ELIAS = new Family("jet_and_elias", "Jet and Elia's Armors",
            List.of("jet_and_elias_armors"), List.of(),
            "No NeoForge 1.21.1 file of the original Jet and Elia's Armors was established, so its namespace "
                    + "lock profile is omitted.");

    public static final Family EPIC_KNIGHTS_ADDONS = new Family("epic_knights_addons", "Epic Knights: Japanese Armory and Ice and Fire",
            List.of("epic_knights__japanese_armory", "epic_knights_ice_and_fire"), List.of(),
            "The only 1.21.1 Japanese Armory port is Fabric, and no NeoForge 1.21.1 release of the Ice and Fire add-on "
                    + "was established; the other Epic Knights siblings keep their namespace profile.");

    public static final List<Family> ALL = List.of(TINKERS, IMMERSIVE, TOM, SAINTS_DRAGONS, JEWELCRAFT,
            STALWART_DUNGEONS, MORE_VANILLA_ARMOR, SPARTAN_ADDONS, JET_AND_ELIAS, EPIC_KNIGHTS_ADDONS);

    /** The omitted family that owns a perk or Power id, if any. */
    public static Optional<Family> ownerOf(String contentId) {
        for (Family family : ALL) {
            if (family.owns(contentId)) return Optional.of(family);
        }
        return Optional.empty();
    }

    public static boolean isOmitted(String contentId) {
        return ownerOf(contentId).isPresent();
    }

    /** The omitted family a mod id belongs to, if any. */
    public static Optional<Family> ownerOfMod(String modId) {
        for (Family family : ALL) {
            if (family.modIds().contains(modId)) return Optional.of(family);
        }
        return Optional.empty();
    }
}
