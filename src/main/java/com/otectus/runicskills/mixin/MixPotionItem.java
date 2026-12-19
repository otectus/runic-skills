package com.otectus.runicskills.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.otectus.runicskills.common.effects.EffectApplicationContext;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import java.util.function.Consumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PotionItem.class)
public abstract class MixPotionItem {
    /**
     * 1.21 applies a drunk potion through {@code PotionContents#forEachEffect} with a lambda that calls
     * {@code addEffect} for each lasting effect (and applies instant ones directly), so the call site the
     * 1.20.1 hook wrapped is no longer in {@code finishUsingItem}. The consumer is wrapped instead: each
     * effect is offered to it inside its own POTION application context, and the context is read only
     * by the incoming-effect policy on {@code addEffect}, so instant effects are unaffected, as before.
     */
    @WrapOperation(method = "finishUsingItem", require = 1, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/item/alchemy/PotionContents;forEachEffect(Ljava/util/function/Consumer;)V"))
    private void runicskills$potionEffect(PotionContents contents, Consumer<MobEffectInstance> apply,
                                          Operation<Void> original,
                                          net.minecraft.world.item.ItemStack stack, net.minecraft.world.level.Level level,
                                          LivingEntity drinker) {
        original.call(contents, (Consumer<MobEffectInstance>) effect -> EffectApplicationContext.apply(drinker, effect,
                EffectApplicationContext.Origin.POTION, () -> { apply.accept(effect); return null; }));
    }
}
