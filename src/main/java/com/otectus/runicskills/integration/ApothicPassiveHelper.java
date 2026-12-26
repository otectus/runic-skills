package com.otectus.runicskills.integration;

import dev.shadowsoffire.attributeslib.api.ALObjects;
import net.minecraft.world.entity.ai.attributes.Attribute;

/**
 * Isolates Apothic Attributes class references for safe conditional loading.
 * This class must ONLY be loaded when Apothic Attributes (attributeslib) is present.
 */
public class ApothicPassiveHelper {

    // --- Attribute Delegation Getters ---

    public static Attribute getCritDamage() {
        return ALObjects.Attributes.CRIT_DAMAGE.get();
    }

    public static Attribute getMiningSpeed() {
        return ALObjects.Attributes.MINING_SPEED.get();
    }

    public static Attribute getArrowDamage() {
        return ALObjects.Attributes.ARROW_DAMAGE.get();
    }

    // --- New Conditional Passive Factory Methods ---

    public static Attribute getLifeSteal() {
        return ALObjects.Attributes.LIFE_STEAL.get();
    }

    public static Attribute getHealingReceived() {
        return ALObjects.Attributes.HEALING_RECEIVED.get();
    }

    public static Attribute getDrawSpeed() {
        return ALObjects.Attributes.DRAW_SPEED.get();
    }

    public static Attribute getDodgeChance() {
        return ALObjects.Attributes.DODGE_CHANCE.get();
    }

    public static Attribute getExperienceGained() {
        return ALObjects.Attributes.EXPERIENCE_GAINED.get();
    }

    public static Attribute getColdDamage() {
        return ALObjects.Attributes.COLD_DAMAGE.get();
    }

    public static Attribute getCritChance() {
        return ALObjects.Attributes.CRIT_CHANCE.get();
    }

    public static Attribute getFireDamage() {
        return ALObjects.Attributes.FIRE_DAMAGE.get();
    }

    public static Attribute getArrowVelocity() {
        return ALObjects.Attributes.ARROW_VELOCITY.get();
    }

    public static Attribute getArmorPierce() {
        return ALObjects.Attributes.ARMOR_PIERCE.get();
    }
}
