package com.otectus.runicskills.common.combat;

import com.otectus.runicskills.registry.RegistryTags;
import com.otectus.runicskills.registry.availability.Availability;
import com.otectus.runicskills.registry.perks.Perk;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.neoforge.registries.DeferredHolder;

/** What counts as spell damage, for the perks that raise it, reduce it or dodge it. */
public final class SpellDamage {

    private SpellDamage() {
    }

    public static boolean is(DamageSource source) {
        return source.is(RegistryTags.DamageTypes.SPELL);
    }

    /**
     * For a perk that also has a standalone form. While it runs standalone only vanilla magic counts,
     * so switching an integration off really does keep the perk away from that mod's spells.
     */
    public static boolean countsFor(DeferredHolder<Perk, Perk> perk, DamageSource source) {
        return is(source) && (Availability.isNative(perk) || fromNamespace(source, "minecraft"));
    }

    /** A spell that travels: a bolt, an orb, a thrown potion. Not a touch and not a mundane arrow. */
    public static boolean isProjectile(DamageSource source) {
        return is(source) && source.getDirectEntity() instanceof Projectile;
    }

    /** Whether the damage type was registered by this mod id. */
    public static boolean fromNamespace(DamageSource source, String namespace) {
        return source.typeHolder().unwrapKey().map(key -> namespace.equals(key.location().getNamespace())).orElse(false);
    }
}
