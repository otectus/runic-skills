package com.otectus.runicskills.mixin;

import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * Scholar: hides enchantment names from players who have not taken the perk, when the pack opts in with
 * {@code enableScholarEnchantmentHiding} (default false, in which case names always render).
 *
 * <p>On 1.20.1 this hooked {@code ItemStack.appendEnchantmentNames}, which both an item's tooltip and an
 * enchanted book's stored-enchantment tooltip called. 1.21 renders both through this component's
 * {@code addToTooltip} ({@code enchantments} and {@code stored_enchantments} are both
 * {@code ItemEnchantments}), so this is the same place one level down, and it keeps vanilla's own
 * hide-tooltip flag: a component hidden from tooltips shows no lock lines either.
 *
 * <p>Tooltips render for the reading player only, so the no-argument
 * {@link com.otectus.runicskills.registry.perks.Perk#isEnabled()} — the local player's rank, honouring
 * {@code disabledPerks} — is the right question; on a dedicated server it answers false, the safe side.
 */
@Mixin(ItemEnchantments.class)
public abstract class MixItemEnchantments {
    @Shadow @Final boolean showInTooltip;

    @Shadow public abstract int size();

    @Inject(method = "addToTooltip", at = @At("HEAD"), cancellable = true, require = 1)
    private void runicskills$scholar(Item.TooltipContext context, Consumer<Component> tooltip, TooltipFlag flag,
                                     CallbackInfo ci) {
        if (!HandlerCommonConfig.HANDLER.instance().enableScholarEnchantmentHiding) return;
        if (RegistryPerks.SCHOLAR != null && RegistryPerks.SCHOLAR.get().isEnabled()) return;
        ci.cancel();
        if (!this.showInTooltip) return;
        for (int i = 0; i < size(); i++) {
            tooltip.accept(Component.translatable("tooltip.perk.scholar.lock_item").withStyle(ChatFormatting.GRAY));
        }
    }
}
