package com.otectus.runicskills.integration.immersive.tanning;

import com.otectus.immersivetanning.api.event.HideFleshedEvent;
import com.otectus.immersivetanning.api.event.LeatherworkStitchedEvent;
import com.otectus.immersivetanning.leather.TanningQuality;
import com.otectus.immersivetanning.registry.ModItems;
import com.otectus.runicskills.common.crafting.CraftOperationKind;
import com.otectus.runicskills.common.crafting.CraftResultTransformer;
import com.otectus.runicskills.common.crafting.CraftingExecutionGuard;
import com.otectus.runicskills.common.util.ProcRoll;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.immersive.ImmersivePerks;
import com.otectus.runicskills.integration.immersive.ImmersivePowers;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * What fleshing a hide and stitching a piece are worth to a Runic Skills player. Both events are
 * posted before the result is made, with a mutable score, so the perks change the piece rather than
 * patching it afterwards; the bench's own experience and Masterwork advancement then follow.
 */
public final class TanningCraftBridge {
    /** Tanner's Rhythm: a hide fleshed while the window is open gains this much score. */
    static final int RHYTHM_FLESHING_BONUS = 10;

    @SubscribeEvent
    public void onFleshed(HideFleshedEvent event) {
        if (!TanningBootstrap.enabled()) return;
        ServerPlayer player = event.getEntity();
        if (player == null || player instanceof FakePlayer) return;
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        int score = event.getScore();
        if (ImmersivePerks.enabled(RegistryPerks.IMT_CLEAN_FLESH, player)) score += cfg.imtCleanFleshPoints;
        if (ImmersivePowers.windowOpen(player, RegistryPowers.IMT_TANNERS_RHYTHM)) {
            score += RHYTHM_FLESHING_BONUS;
            ImmersivePowers.spendWindow(player, RegistryPowers.IMT_TANNERS_RHYTHM);
        }
        event.setScore(score);
    }

    @SubscribeEvent
    public void onStitched(LeatherworkStitchedEvent event) {
        if (!TanningBootstrap.enabled()) return;
        ServerPlayer player = event.getEntity();
        if (player == null || player instanceof FakePlayer) return;
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();

        if (ImmersivePerks.enabled(RegistryPerks.IMT_TIGHT_STITCH, player)) {
            event.setWorkmanship(event.getWorkmanship() + cfg.imtTightStitchPoints);
        }
        if (ImmersivePerks.enabled(RegistryPerks.IMT_THRIFTY_CUTTER, player) && event.getLeatherUsed() > 0
                && ProcRoll.rollsPercent(cfg.imtThriftyCutterPercent)) {
            ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(ModItems.LEATHER_SCRAPS.get(), event.getLeatherUsed()));
        }
        // The crafting perks the bench replaced: Tinker's Touch on the piece, and the smith stamps.
        if (!CraftingExecutionGuard.isReentrant()) {
            try (CraftingExecutionGuard.Scope ignored = CraftingExecutionGuard.enter()) {
                CraftResultTransformer.transform(player, event.getItem(), CraftOperationKind.MANUFACTURE);
            }
        }
        // Tanner's Rhythm opens on a Masterwork: the same overall band the advancement uses.
        int overall = TanningQuality.overallScore(event.getIntegrity(), event.getWorkmanship());
        if (TanningQuality.fromScore(overall) == TanningQuality.MASTERWORK
                && ImmersivePowers.active(player, RegistryPowers.IMT_TANNERS_RHYTHM)) {
            ImmersivePowers.openWindow(player, RegistryPowers.IMT_TANNERS_RHYTHM);
        }
    }
}
