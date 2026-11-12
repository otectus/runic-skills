package com.otectus.runicskills.integration.immersive.enchanting;

import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ImmersivePresence;
import com.otectus.runicskills.integration.immersive.ImmersiveCompatibilityStatus;
import com.otectus.runicskills.integration.immersive.ImmersiveSeams;
import net.minecraftforge.common.MinecraftForge;

import java.util.List;

/**
 * Everything this mod does about Immersive Enchanting. Same shape as {@code SmithingBootstrap}. The
 * plan and result events exist in 1.0.0; only the plan denial (the ritual tier gate) is a 1.1.0 seam,
 * and {@link RitualTierGate} is reached only when it is present.
 */
public final class EnchantingBootstrap {
    static final String MOD_ID = ImmersivePresence.ENCHANTING;

    private static final List<ImmersiveSeams.Seam> SEAMS = List.of(
            ImmersiveSeams.Seam.ENCHANTING_PLAN_EVENT, ImmersiveSeams.Seam.ENCHANTING_RESULT_EVENT,
            ImmersiveSeams.Seam.ENCHANTING_PLAN_DENIAL);

    public EnchantingBootstrap() {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        ImmersiveCompatibilityStatus.publish(MOD_ID, cfg.enableImmersiveEnchantingIntegration
                ? ImmersiveCompatibilityStatus.State.ACTIVE : ImmersiveCompatibilityStatus.State.DISABLED_BY_CONFIG, SEAMS, "");
        MinecraftForge.EVENT_BUS.register(new EnchantingRitualBridge());
    }

    static boolean enabled() {
        return HandlerCommonConfig.HANDLER.instance().enableImmersiveEnchantingIntegration;
    }
}
