package com.otectus.runicskills.integration;

import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;

/**
 * Isolates Iron's Spellbooks class references for safe conditional loading.
 * This class must ONLY be loaded when Iron's Spellbooks is present.
 */
public class IronsSpellsPassiveHelper {

    public static Holder<Attribute> getSpellPower() {
        return AttributeRegistry.SPELL_POWER;
    }

    public static Holder<Attribute> getMaxMana() {
        return AttributeRegistry.MAX_MANA;
    }

    public static Holder<Attribute> getCastTimeReduction() {
        return AttributeRegistry.CAST_TIME_REDUCTION;
    }
}
