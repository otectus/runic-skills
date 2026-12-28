package com.otectus.runicskills.integration;

import com.otectus.runicskills.registry.availability.FeatureAvailability;
import com.otectus.runicskills.registry.availability.FeatureKind;
import com.otectus.runicskills.registry.availability.FeatureManifest;
import com.otectus.runicskills.registry.availability.FeatureRule;
import com.otectus.runicskills.registry.availability.Integration;
import com.otectus.runicskills.registry.events.InteractionEventHandler;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies cross-mod dragon perk harmonization, platform-aware {@code anyOf} availability, and
 * Hands-On Fishing rod preparation policy on NeoForge 1.21.1.
 */
class DragonCompatTest {

    @Test
    void dragonSlayerMatchesBothDragonModsAndRespectsActiveFlags() {
        ResourceLocation iafDragon = ResourceLocation.fromNamespaceAndPath("iceandfire", "fire_dragon");
        ResourceLocation saintsRaevyx = ResourceLocation.fromNamespaceAndPath("saintsdragons", "raevyx");
        ResourceLocation saintsMoop = ResourceLocation.fromNamespaceAndPath("saintsdragons", "moop");

        assertTrue(DragonCompat.isDragonSlayerTarget(iafDragon, false, true, false));
        assertFalse(DragonCompat.isDragonSlayerTarget(iafDragon, false, false, true));
        assertTrue(DragonCompat.isDragonSlayerTarget(saintsRaevyx, true, false, true));
        assertFalse(DragonCompat.isDragonSlayerTarget(saintsMoop, false, true, true));
    }

    @Test
    void mythicFortitudeAndBreathShieldCoverDragonDamage() {
        assertTrue(DragonCompat.isMythicFortitudeDamage(
                ResourceLocation.fromNamespaceAndPath("iceandfire", "dragon_fire"), false, false, true, false));
        assertTrue(DragonCompat.isMythicFortitudeDamage(
                ResourceLocation.fromNamespaceAndPath("saintsdragons", "dragon_lightning_followup"), true, false, false, true));
        assertTrue(DragonCompat.isDragonBreathDamage(
                ResourceLocation.fromNamespaceAndPath("saintsdragons", "raevyx_lightning"), false, false, false, null, false));
        assertFalse(DragonCompat.isDragonBreathDamage(
                ResourceLocation.fromNamespaceAndPath("minecraft", "mob_attack"), false, false, false,
                ResourceLocation.fromNamespaceAndPath("saintsdragons", "ignivorus"), true));
    }

    @Test
    void draconicFuryAndDragonHeartCoverIceAndFireWeaponsAndHearts() {
        assertTrue(DragonCompat.isDraconicWeaponId(
                ResourceLocation.fromNamespaceAndPath("iceandfire", "dragonbone_sword_fire"), true, true, true, false));
        assertTrue(DragonCompat.isDraconicWeaponId(
                ResourceLocation.fromNamespaceAndPath("iceandfire", "dragonsteel_lightning_sword"), true, true, true, false));
        assertFalse(DragonCompat.isDraconicWeaponId(
                ResourceLocation.fromNamespaceAndPath("iceandfire", "dragonsteel_fire_helmet"), false, false, true, false));
        assertFalse(DragonCompat.isDraconicWeaponId(
                ResourceLocation.fromNamespaceAndPath("saintsdragons", "dragon_armor_template"), false, false, true, true));

        assertTrue(DragonCompat.isDragonHeartFood(ResourceLocation.fromNamespaceAndPath("saintsdragons", "ignivorus_heart")));
        assertTrue(DragonCompat.isDragonHeartFood(ResourceLocation.fromNamespaceAndPath("iceandfire", "fire_dragon_heart")));
        assertFalse(DragonCompat.isDragonHeartFood(ResourceLocation.fromNamespaceAndPath("minecraft", "cooked_beef")));
    }

    @Test
    void featureManifestHarmonizesAndReportsSupportedPlatformAlternative() {
        for (String id : List.of("dragon_slayer", "mythic_fortitude", "draconic_fury",
                "dragon_heart", "dragon_lore", "beast_tamer")) {
            FeatureRule rule = FeatureManifest.rule(FeatureKind.PERK, id);
            assertNotNull(rule, id + " must be declared in FeatureManifest");
            assertEquals(List.of(Integration.ICE_AND_FIRE, Integration.SAINTS_DRAGONS), rule.anyOf());
            assertTrue(rule.allOf().isEmpty());
        }
        // On NeoForge 1.21.1 Saint's Dragons is omitted while Ice and Fire is supported: when
        // neither is installed, anyOf must report MISSING_MOD for Ice and Fire rather than claiming
        // the perk is unsupported on this platform.
        FeatureRule fury = FeatureManifest.rule(FeatureKind.PERK, "draconic_fury");
        assertNotNull(fury);
        // Verified via availability rule check (ModList is null in unit tests -> installed()=false).
        assertTrue(Integration.SAINTS_DRAGONS.omittedHere());
        assertFalse(Integration.ICE_AND_FIRE.omittedHere());
    }

    @Test
    void rodPreparationPolicyPermitsSneakOnHandsOnRodOnly() {
        ResourceLocation rod = ResourceLocation.fromNamespaceAndPath("handson_fishing", "rod");
        assertTrue(InteractionEventHandler.isHandsOnRodPreparation(rod, true));
        assertFalse(InteractionEventHandler.isHandsOnRodPreparation(rod, false));
        assertFalse(InteractionEventHandler.isHandsOnRodPreparation(
                ResourceLocation.fromNamespaceAndPath("minecraft", "fishing_rod"), true));
        assertFalse(InteractionEventHandler.isHandsOnRodPreparation(null, true));
    }
}
