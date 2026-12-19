package com.otectus.runicskills.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.otectus.runicskills.common.durability.DurabilityMath;
import com.otectus.runicskills.common.util.ItemBonusTags;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemStack.class, priority = 500)
public abstract class MixItemStackMaxDamage {
    /**
     * Tinker's Touch — "Items you craft gain X% bonus durability", read back off the item.
     *
     * <p>The producing half is in {@code MixCraftingMenu}, which stamps the configured percentage
     * onto the result as it is created; this is the only place that number turns into durability.
     * Keeping the bonus on the stack rather than on the crafter is what makes the tooltip true
     * after the item is traded away — and it is the only option here anyway, since
     * {@code getMaxDamage} is asked about a stack with no player anywhere in sight.
     *
     * <p>{@code @ModifyReturnValue} rather than an {@code @Inject}: the item's own maximum (and
     * any other mod's adjustment to it) is the input, so an unstamped item returns bit-for-bit
     * what vanilla returned.
     *
     * <p>Hot path — this runs for every durability bar, every tooltip and every damage comparison.
     * {@link ItemBonusTags#read} does a null check and one {@code contains} before anything else
     * and allocates nothing when the tag is absent, which is the overwhelmingly common case.
     *
     * <p><b>Priority 500</b>, so this applies before the other mods' {@code getMaxDamage} injectors
     * (default 1000). Overgeared, for one, multiplies the value it receives at {@code RETURN} by its
     * forging quality and returns early from a cancellable callback; applied after it, this hook would
     * see neither the right input nor that early return. Applied first, the bonus is part of the value
     * every later adjustment receives, so the multipliers compose.
     */
    @ModifyReturnValue(method = "getMaxDamage()I", at = @At("RETURN"), require = 1)
    private int runicskills$applyBonusDurability(int original) {
        ItemStack self = (ItemStack) (Object) this;
        // A native item's durability stamp is applied by its own mod's stat system (spec §5.4:
        // "one native consumer"), so applying it here as well would pay the bonus twice.
        if (ItemBonusTags.isNativeItem(self)) return original;
        int bonus = ItemBonusTags.read(self, ItemBonusTags.BONUS_DURABILITY);
        if (bonus <= 0) return original;
        return DurabilityMath.scaledMaxDamage(original, bonus);
    }
}
