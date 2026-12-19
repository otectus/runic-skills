package com.otectus.runicskills.integration.immersive.jewelry;

import com.otectus.immersivejewelry.api.event.GemCutEvent;
import com.otectus.immersivejewelry.api.event.JewelryCraftedEvent;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.api.jewelry.SettingDefect;
import com.otectus.immersivejewelry.quality.CutGrade;
import com.otectus.immersivejewelry.quality.Workmanship;
import com.otectus.runicskills.common.crafting.CraftOperationKind;
import com.otectus.runicskills.common.crafting.CraftResultTransformer;
import com.otectus.runicskills.common.crafting.CraftingExecutionGuard;
import com.otectus.runicskills.common.util.ProcRoll;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.immersive.ImmersivePerks;
import com.otectus.runicskills.integration.immersive.ImmersivePowers;
import com.otectus.runicskills.integration.immersive.ImmersiveSeams;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.EnumSet;
import java.util.Set;

/**
 * What setting a piece and cutting a stone are worth to a Runic Skills player. The crafted event
 * carries the live piece before it is placed on the bench, so the setting perks rewrite its data in
 * place and Workmanship is recomputed from Immersive Jewelry's own weights; the cut event is settable
 * since Immersive Jewelry 1.1.0, so on an older build only the Lapidary Trance trigger runs.
 */
public final class JewelryCraftBridge {
    /** Lapidary Trance: setting quality added to the next piece set while the window is open. */
    static final float TRANCE_SETTING_BONUS = 0.10F;

    @SubscribeEvent
    public void onCrafted(JewelryCraftedEvent event) {
        if (!JewelryBootstrap.enabled() || !(event.getEntity() instanceof ServerPlayer jeweler) || jeweler instanceof FakePlayer) return;
        ItemStack piece = event.getItem();
        if (piece.isEmpty()) return;
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        JewelryData data = JewelryData.get(piece).orElse(event.getData());
        if (data != null) {
            float setting = data.settingQuality();
            Set<SettingDefect> defects = data.defects().isEmpty() ? EnumSet.noneOf(SettingDefect.class) : EnumSet.copyOf(data.defects());
            boolean changed = false;
            if (ImmersivePerks.enabled(RegistryPerks.IMJ_STEADY_SETTING, jeweler)) {
                setting = Math.min(1F, setting + cfg.imjSteadySettingHundredths / 100F);
                changed = true;
            }
            if (ImmersivePowers.spendWindow(jeweler, RegistryPowers.IMJ_LAPIDARY_TRANCE)) {
                setting = Math.min(1F, setting + TRANCE_SETTING_BONUS);
                changed = true;
            }
            if (!defects.isEmpty() && ImmersivePerks.enabled(RegistryPerks.IMJ_FLAWLESS_PRONG, jeweler)
                    && ProcRoll.rollsPercent(cfg.imjFlawlessProngPercent)) {
                defects.remove(defects.iterator().next());
                changed = true;
            }
            if (changed) {
                float workmanship = Workmanship.compute(data.smithingQuality(), data.cutQuality(), setting);
                data.withSetting(setting, workmanship, defects).apply(piece);
            }
        }
        if (!CraftingExecutionGuard.isReentrant()) {
            try (CraftingExecutionGuard.Scope ignored = CraftingExecutionGuard.enter()) {
                CraftResultTransformer.transform(jeweler, piece, CraftOperationKind.MANUFACTURE);
            }
        }
        com.otectus.runicskills.registry.perks.ConvergencePerk.tryAward(jeweler, piece);
    }

    @SubscribeEvent
    public void onCut(GemCutEvent event) {
        if (!JewelryBootstrap.enabled() || !(event.getEntity() instanceof ServerPlayer cutter) || cutter instanceof FakePlayer) return;
        GemData after = event.getAfter();
        boolean settable = ImmersiveSeams.available(ImmersiveSeams.Seam.JEWELRY_CUT_EVENT_SETTABLE);
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        if (after == null) {
            if (settable && ImmersivePerks.enabled(RegistryPerks.IMJ_GEM_SAVER, cutter)) event.addExtraDust(cfg.imjGemSaverDust);
            return;
        }
        if (settable && ImmersivePerks.enabled(RegistryPerks.IMJ_LAPIDARYS_EYE, cutter)) {
            event.setCutQuality(after.cutQuality() + cfg.imjLapidarysEyeHundredths / 100F);
            after = event.getAfter() != null ? event.getAfter() : after;
        }
        if (CutGrade.of(after.cutQuality()) == CutGrade.FLAWLESS && ImmersivePowers.active(cutter, RegistryPowers.IMJ_LAPIDARY_TRANCE)) {
            ImmersivePowers.openWindow(cutter, RegistryPowers.IMJ_LAPIDARY_TRANCE);
        }
    }
}
