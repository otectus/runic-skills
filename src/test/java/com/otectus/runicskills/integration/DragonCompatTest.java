package com.otectus.runicskills.integration;

import com.otectus.runicskills.registry.availability.FeatureKind;
import com.otectus.runicskills.registry.availability.FeatureManifest;
import com.otectus.runicskills.registry.availability.FeatureRule;
import com.otectus.runicskills.registry.availability.Integration;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies cross-mod dragon perk harmonization between Ice and Fire and Saint's Dragons.
 */
class DragonCompatTest {

    @Test
    void dragonSlayerMatchesBothDragonModsAndRespectsActiveFlags() {
        ResourceLocation iafDragon = new ResourceLocation("iceandfire", "fire_dragon");
        ResourceLocation saintsRaevyx = new ResourceLocation("saintsdragons", "raevyx");
        ResourceLocation saintsIgnivorus = new ResourceLocation("saintsdragons", "ignivorus");
        ResourceLocation saintsMoop = new ResourceLocation("saintsdragons", "moop");
        ResourceLocation zombie = new ResourceLocation("minecraft", "zombie");

        assertTrue(DragonCompat.isDragonSlayerTarget(iafDragon, false, true, false));
        assertFalse(DragonCompat.isDragonSlayerTarget(iafDragon, false, false, true),
                "Disabled Ice and Fire integration must not trigger Dragon Slayer on IAF entities");

        assertTrue(DragonCompat.isDragonSlayerTarget(saintsRaevyx, true, false, true));
        assertTrue(DragonCompat.isDragonSlayerTarget(saintsIgnivorus, false, false, true),
                "Named Saint's Dragons species must match even before tag binding");
        assertFalse(DragonCompat.isDragonSlayerTarget(saintsRaevyx, true, true, false),
                "Absent Saint's Dragons must not match");
        assertFalse(DragonCompat.isDragonSlayerTarget(saintsMoop, false, true, true),
                "Non-dragon Saint's Dragons fish (moop) must not trigger Dragon Slayer");
        assertFalse(DragonCompat.isDragonSlayerTarget(zombie, false, true, true));
    }

    @Test
    void mythicFortitudeCoversBothDragonDamageSuites() {
        assertTrue(DragonCompat.isMythicFortitudeDamage(
                new ResourceLocation("iceandfire", "dragon_fire"), false, false, true, false));
        assertTrue(DragonCompat.isMythicFortitudeDamage(
                new ResourceLocation("iceandfire", "dragon_lightning"), false, false, true, false));
        assertFalse(DragonCompat.isMythicFortitudeDamage(
                new ResourceLocation("iceandfire", "dragon_ice"), false, false, false, true));

        assertTrue(DragonCompat.isMythicFortitudeDamage(
                new ResourceLocation("saintsdragons", "dragon_attack"), false, false, false, true));
        assertTrue(DragonCompat.isMythicFortitudeDamage(
                new ResourceLocation("saintsdragons", "dragon_lightning_followup"), true, false, false, true));
        assertTrue(DragonCompat.isMythicFortitudeDamage(
                new ResourceLocation("saintsdragons", "raevyx_lightning"), true, false, false, true));
        assertTrue(DragonCompat.isMythicFortitudeDamage(
                new ResourceLocation("minecraft", "on_fire"), true, true, false, true),
                "Elemental attacks sourced from a Saint's Dragon must trigger Mythic Fortitude");
        assertFalse(DragonCompat.isMythicFortitudeDamage(
                new ResourceLocation("minecraft", "mob_attack"), false, false, true, true));
    }

    @Test
    void dragonBreathShieldCoversEnderIafAndSaintsDragons() {
        assertTrue(DragonCompat.isDragonBreathDamage(
                new ResourceLocation("minecraft", "dragon_breath"), true, true, false, null, false));
        assertTrue(DragonCompat.isDragonBreathDamage(
                new ResourceLocation("iceandfire", "dragon_ice"), false, false, false, null, false));
        assertTrue(DragonCompat.isDragonBreathDamage(
                new ResourceLocation("saintsdragons", "raevyx_lightning"), false, false, false, null, false));
        assertTrue(DragonCompat.isDragonBreathDamage(
                new ResourceLocation("minecraft", "magic"), false, true, false,
                new ResourceLocation("saintsdragons", "ignivorus"), true),
                "Non-melee breath/ability attacks from Saint's Dragons must trigger Dragon Breath Shield");
        assertFalse(DragonCompat.isDragonBreathDamage(
                new ResourceLocation("minecraft", "mob_attack"), false, false, false,
                new ResourceLocation("saintsdragons", "ignivorus"), true),
                "Ordinary melee bites must not trigger Dragon Breath Shield");
    }

    @Test
    void draconicFuryMatchesWeaponsFromEitherModAndRejectsNonWeapons() {
        assertTrue(DragonCompat.isDraconicWeaponId(
                new ResourceLocation("saintsdragons", "dragonlord_sword"), true, true, false, true));
        assertTrue(DragonCompat.isDraconicWeaponId(
                new ResourceLocation("saintsdragons", "blood_tempest_katana"), true, true, false, true));
        assertTrue(DragonCompat.isDraconicWeaponId(
                new ResourceLocation("iceandfire", "dragonbone_sword_fire"), true, true, true, false));
        assertTrue(DragonCompat.isDraconicWeaponId(
                new ResourceLocation("iceandfire", "dragonsteel_ice_sword"), true, true, true, false));
        assertTrue(DragonCompat.isDraconicWeaponId(
                new ResourceLocation("epic_knights_ice_and_fire", "dragonsteel_fire_pike"), false, true, true, false));

        assertFalse(DragonCompat.isDraconicWeaponId(
                new ResourceLocation("saintsdragons", "dragon_armor_template"), false, false, true, true));
        assertFalse(DragonCompat.isDraconicWeaponId(
                new ResourceLocation("saintsdragons", "raevyx_armor_set"), false, false, true, true));
        assertFalse(DragonCompat.isDraconicWeaponId(
                new ResourceLocation("iceandfire", "dragonsteel_fire_helmet"), false, false, true, true));
        assertFalse(DragonCompat.isDraconicWeaponId(
                new ResourceLocation("iceandfire", "dragonsteel_fire_pickaxe"), false, true, true, true));
        assertFalse(DragonCompat.isDraconicWeaponId(
                new ResourceLocation("iceandfire", "fire_dragon_blood"), false, false, true, true));
    }

    @Test
    void dragonHeartMatchesBothModsIncludingIgnivorusHeart() {
        assertTrue(DragonCompat.isDragonHeartFood(new ResourceLocation("saintsdragons", "ignivorus_heart")));
        assertTrue(DragonCompat.isDragonHeartFood(new ResourceLocation("saintsdragons", "hearty_dragon_meal")));
        assertTrue(DragonCompat.isDragonHeartFood(new ResourceLocation("iceandfire", "fire_dragon_heart")));
        assertTrue(DragonCompat.isDragonHeartFood(new ResourceLocation("iceandfire", "ice_dragon_heart")));
        assertTrue(DragonCompat.isDragonHeartFood(new ResourceLocation("iceandfire", "lightning_dragon_heart")));
        assertFalse(DragonCompat.isDragonHeartFood(new ResourceLocation("saintsdragons", "cooked_moop")));
        assertFalse(DragonCompat.isDragonHeartFood(new ResourceLocation("minecraft", "cooked_beef")));
    }

    @Test
    void hatchlingMatchingSeparatesDragonsFromOtherMythicalCreatures() {
        assertTrue(DragonCompat.isDragonHatchlingType(
                new ResourceLocation("iceandfire", "fire_dragon"), false, true, false));
        assertTrue(DragonCompat.isDragonHatchlingType(
                new ResourceLocation("saintsdragons", "raevyx"), true, false, true));
        assertFalse(DragonCompat.isDragonHatchlingType(
                new ResourceLocation("iceandfire", "hippogryph"), false, true, true),
                "Dragon Lore applies to dragon hatchlings, not hippogryphs");
    }

    @Test
    void featureManifestHarmonizesCrossDragonPerksWhileScopingIafEquipment() {
        for (String id : List.of("dragon_slayer", "mythic_fortitude", "draconic_fury",
                "dragon_heart", "dragon_lore", "beast_tamer")) {
            FeatureRule rule = FeatureManifest.rule(FeatureKind.PERK, id);
            assertNotNull(rule, id + " must be declared in FeatureManifest");
            assertEquals(List.of(Integration.ICE_AND_FIRE, Integration.SAINTS_DRAGONS), rule.anyOf(),
                    id + " must accept either Ice and Fire or Saint's Dragons");
            assertTrue(rule.allOf().isEmpty(), id + " must not require both dragon mods simultaneously");
        }
        for (String id : List.of("dragon_bone_mastery", "dragon_scale_armor", "dragonhide",
                "dragon_magic", "myrmex_carapace")) {
            FeatureRule rule = FeatureManifest.rule(FeatureKind.PERK, id);
            assertNotNull(rule, id + " must be declared in FeatureManifest");
            assertEquals(List.of(Integration.ICE_AND_FIRE), rule.allOf(),
                    id + " is Ice-and-Fire-specific equipment and must remain scoped to Ice and Fire");
        }
    }
}
