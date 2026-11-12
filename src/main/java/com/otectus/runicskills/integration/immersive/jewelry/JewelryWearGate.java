package com.otectus.runicskills.integration.immersive.jewelry;

import com.otectus.immersivejewelry.api.integration.IJewelryWearGate;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * A worn piece the wearer's skills do not cover stays worn and inert, like a broken one, and the
 * built-in slots refuse to take it. Asked on both sides, so it reads the definitions of the side it is
 * on and the synced skill capability; Curios placement is refused by Runic's own Curios handler.
 */
public final class JewelryWearGate implements IJewelryWearGate {
    @Override
    public boolean mayWear(Player player, ItemStack piece, JewelryData data) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        if (!JewelryBootstrap.enabled() || !cfg.enableImmersiveLockItems || !cfg.enableItemLocks) return true;
        if (player == null || data == null || player.isCreative()) return true;
        return ImmersiveJewelryRequirementResolver.meets(player,
                ImmersiveJewelryRequirementResolver.requirements(data, JewelryDefinitions.get(player.level())));
    }
}
