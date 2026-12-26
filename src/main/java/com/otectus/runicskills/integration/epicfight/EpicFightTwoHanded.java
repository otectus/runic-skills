package com.otectus.runicskills.integration.epicfight;

import com.otectus.runicskills.common.combat.TwoHandedWielding;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.EpicFightPresence;
import net.minecraft.world.item.ItemStack;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.item.CapabilityItem;
import yesman.epicfight.world.capabilities.item.Style;

/**
 * Epic Fight's answer to {@link TwoHandedWielding.Source} for Titan's Grip.
 *
 * <p>Loaded reflectively via {@link TwoHandedWielding#installSource} only when Epic Fight is
 * installed. Never passes a null {@code LivingEntityPatch} blindly to dynamic style lambdas:
 * {@link CapabilityItem#canBePlacedOffhand()} is a direct boolean field read on
 * {@code WeaponCapability} ({@code false} on greatswords, spears, tachis, longswords, uchigatanas),
 * and constant {@code TWO_HAND} style providers are probed defensively.
 */
public final class EpicFightTwoHanded implements TwoHandedWielding.Source {

    @Override
    public String name() {
        return EpicFightPresence.MOD_ID;
    }

    @Override
    public boolean isTwoHanded(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (!HandlerCommonConfig.HANDLER.instance().enableEpicFightIntegration) return false;
        CapabilityItem cap = EpicFightCapabilities.getItemStackCapability(stack);
        if (cap == null || cap.isEmpty()) return false;
        if (!cap.canBePlacedOffhand()) {
            return true;
        }
        try {
            Style style = cap.getStyle(null);
            return style != null && !style.canUseOffhand();
        } catch (RuntimeException ignored) {
            return false;
        }
    }
}
