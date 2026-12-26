package com.otectus.runicskills.integration;

import com.hollingsworth.arsnouveau.api.perk.PerkAttributes;
import net.minecraft.world.entity.ai.attributes.Attribute;

/**
 * Isolates Ars Nouveau class references for safe conditional loading.
 * This class must ONLY be loaded when Ars Nouveau is present.
 */
public class ArsNouveauPassiveHelper {

    public static Attribute getArsSpellDamage() {
        return PerkAttributes.SPELL_DAMAGE_BONUS.get();
    }

    public static Attribute getArsFlatMana() {
        return PerkAttributes.FLAT_MANA_BONUS.get();
    }

    public static Attribute getArsWarding() {
        return PerkAttributes.WARDING.get();
    }
}
