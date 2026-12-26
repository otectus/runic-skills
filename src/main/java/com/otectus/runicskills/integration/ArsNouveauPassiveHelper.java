package com.otectus.runicskills.integration;

import com.hollingsworth.arsnouveau.api.perk.PerkAttributes;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;

/**
 * Isolates Ars Nouveau class references for safe conditional loading.
 * This class must ONLY be loaded when Ars Nouveau is present.
 */
public class ArsNouveauPassiveHelper {

    public static Holder<Attribute> getArsSpellDamage() {
        return PerkAttributes.SPELL_DAMAGE_BONUS;
    }

    public static Holder<Attribute> getArsFlatMana() {
        // Ars 4.x FLAT_MANA_BONUS is MAX_MANA in Ars 5 (flat maximum-mana bonus, the same attribute).
        return PerkAttributes.MAX_MANA;
    }

    public static Holder<Attribute> getArsWarding() {
        return PerkAttributes.WARDING;
    }
}
