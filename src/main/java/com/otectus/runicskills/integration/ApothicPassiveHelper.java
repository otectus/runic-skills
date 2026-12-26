package com.otectus.runicskills.integration;

import dev.shadowsoffire.apothic_attributes.api.ALObjects;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;

/**
 * Isolates Apothic Attributes class references for safe conditional loading.
 * This class must ONLY be loaded when Apothic Attributes (apothic_attributes) is present.
 */
public class ApothicPassiveHelper {

    // --- Attribute Delegation Getters ---

    public static Holder<Attribute> getCritDamage() {
        return ALObjects.Attributes.CRIT_DAMAGE;
    }

    public static Holder<Attribute> getMiningSpeed() {
        return ALObjects.Attributes.MINING_SPEED;
    }

    public static Holder<Attribute> getArrowDamage() {
        return ALObjects.Attributes.ARROW_DAMAGE;
    }

    // --- New Conditional Passive Factory Methods ---

    public static Holder<Attribute> getLifeSteal() {
        return ALObjects.Attributes.LIFE_STEAL;
    }

    public static Holder<Attribute> getHealingReceived() {
        return ALObjects.Attributes.HEALING_RECEIVED;
    }

    public static Holder<Attribute> getDrawSpeed() {
        return ALObjects.Attributes.DRAW_SPEED;
    }

    public static Holder<Attribute> getDodgeChance() {
        return ALObjects.Attributes.DODGE_CHANCE;
    }

    public static Holder<Attribute> getExperienceGained() {
        return ALObjects.Attributes.EXPERIENCE_GAINED;
    }

    public static Holder<Attribute> getColdDamage() {
        return ALObjects.Attributes.COLD_DAMAGE;
    }

    public static Holder<Attribute> getCritChance() {
        return ALObjects.Attributes.CRIT_CHANCE;
    }

    public static Holder<Attribute> getFireDamage() {
        return ALObjects.Attributes.FIRE_DAMAGE;
    }

    public static Holder<Attribute> getArrowVelocity() {
        return ALObjects.Attributes.ARROW_VELOCITY;
    }

    public static Holder<Attribute> getArmorPierce() {
        return ALObjects.Attributes.ARMOR_PIERCE;
    }
}
