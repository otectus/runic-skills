package com.otectus.runicskills.mixin;

import com.otectus.runicskills.common.durability.WearAvoidance;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerPlayer;
import com.otectus.runicskills.registry.RegistryPerks;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Durability, enchantment display and saved-data recovery on {@link ItemStack}.
 *
 * <p>This class is always applied. The count persistence hooks that used to live here moved to
 * the Pack Mule representation mixins, which the mixin plugin can switch off when another mod owns the count
 * representation; skipping <i>this</i> class to avoid that one collision would also remove
 * Unbreakable, Lucky Break, Tinker's Touch and Scholar, which have nothing to do with it.
 */
@Mixin({ItemStack.class})
public abstract class MixItemStack {
    /**
     * Reduces the durability actually spent on an item, for every perk whose tooltip promises
     * exactly that: Unbreakable, Unbreaking Mastery, Gadgeteer, Lock Expert, Lucky Break
     * ("Tool durability loss has a chance to be ignored" — a chance to ignore a point of loss is
     * not the same thing as healing the item afterwards, which is what it used to do) and
     * Precision Tools.
     *
     * <p>All of them used to be implemented as a periodic repair on the once-per-second attribute
     * pass, which is a different mechanic wearing their names (RS10-004, RS-205-01): repair cannot
     * save an item that is about to break on its next use, it silently mends gear the player never
     * damaged, it acts on whichever equipped stack is damaged first rather than the one being used,
     * and it did nothing at all for an item sitting at full durability while being hammered. This
     * is the one place vanilla actually spends durability — the same method that rolls Unbreaking —
     * so it is where "loss reduced", "Unbreaking chance increased" and "loss ignored" belong.
     *
     * <p>{@code @ModifyVariable} on the amount rather than cancelling the call: the surrounding
     * method still rolls Unbreaking, still fires the break callback, and still behaves exactly as
     * vanilla for everyone who has neither perk.
     *
     * <p>The sum itself lives in {@link WearAvoidance}, because vanilla is no longer the only place
     * durability is spent: a Tinkers' tool never reaches this method at all, and its own seam has
     * to reach the same numbers or the two would be different perks with one tooltip.
     */
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(
            method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/Item;damageItem(Lnet/minecraft/world/item/ItemStack;ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)I"),
            require = 1)
    private int runicskills$reduceDurabilityLoss(int amount,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) net.minecraft.world.entity.LivingEntity entity) {
        // 1.21 spends durability here: the item's own damageItem hook first (this value), then the
        // Unbreaking roll in EnchantmentHelper.processDurabilityChange. The Forge line reduced the
        // amount at the head of ItemStack#hurt, which ran after damageItem and before Unbreaking, so
        // the reduction is applied to damageItem's result, exactly that place in the order.
        if (!(entity instanceof ServerPlayer user) || amount <= 0) return amount;
        return WearAvoidance.reduce(user, (ItemStack) (Object) this, amount, user.getRandom());
    }

    // Bonus durability (Tinker's Touch) lives in MixItemStackMaxDamage, which applies before other
    // mods' getMaxDamage injectors so their multipliers compose with it.

}
