package com.otectus.runicskills.mixin;

import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.IWrappedCaster;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.otectus.runicskills.integration.ArsNouveauIntegration;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The committed mana payment of an Ars Nouveau cast, observed where Ars makes it.
 *
 * <p>Ars Nouveau 5.13.5 (NeoForge 1.21.1) pays once, in {@code SpellResolver#expendMana()}, after a
 * cast has succeeded (projectile casts included): it computes {@code getExpendedCost()} and hands it to
 * the wrapped caster's {@code expendMana(int)}, which for a player debits the {@code MANA_CAPABILITY}
 * attachment. The 4.12 line debited through a {@code LazyOptional} there instead, which is what the
 * Forge edition wrapped. The payment is measured as the player's mana before and after that one call,
 * so a listener that casts another spell while the cost is being quoted cannot be counted twice, and
 * turrets (which {@code expendMana} returns early for) never reach it.
 *
 * <p>Applied only to the Ars build this was read against ({@code HookProfiles.ARS_NOUVEAU}).
 */
@Pseudo
@Mixin(targets = "com.hollingsworth.arsnouveau.api.spell.SpellResolver")
public abstract class MixArsSpellPayment {
    @Shadow public SpellContext spellContext;

    @WrapOperation(method = "expendMana()V", require = 1,
            at = @At(value = "INVOKE", target = "Lcom/hollingsworth/arsnouveau/api/spell/wrapped_caster/IWrappedCaster;expendMana(I)V"))
    private void runicskills$committedManaPayment(IWrappedCaster caster, int cost, Operation<Void> original) {
        var unwrapped = spellContext == null ? null : spellContext.getUnwrappedCaster();
        var mana = unwrapped instanceof ServerPlayer player ? CapabilityRegistry.getMana(player) : null;
        double before = mana == null ? 0.0 : mana.getCurrentMana();
        original.call(caster, cost);
        if (mana != null && unwrapped instanceof ServerPlayer player) {
            ArsNouveauIntegration.onManaPaid(player, before, mana.getCurrentMana());
        }
    }
}
