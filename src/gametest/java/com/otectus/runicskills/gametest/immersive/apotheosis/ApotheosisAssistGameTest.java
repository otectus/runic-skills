package com.otectus.runicskills.gametest.immersive.apotheosis;

import com.otectus.immersiveapotheosis.api.ImmersiveApotheosisAPI;
import com.otectus.immersiveapotheosis.minigame.Station;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.gametest.MockPlayers;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistrySkills;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Practiced Hands reaches Immersive Apotheosis's window through the registered assist source. */
// Registered by ImmersiveGameTests only when the mod is present; no @GameTestHolder, or Forge's
// annotation scan would load this class (and the Immersive types it names) in every profile.
@PrefixGameTestTemplate(false)
public class ApotheosisAssistGameTest {

    @GameTest(template = "empty", templateNamespace = RunicSkills.MOD_ID)
    public static void practicedHandsWidensTheWindowOnlyWithThePerk(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "practiced_hands");
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        double base = ImmersiveApotheosisAPI.assistance(player, Station.SALVAGING);
        if (Math.abs(base - 1.0) > 1e-9) throw new GameTestAssertException("no perk: 1.0, got " + base);
        SkillCapability capability = SkillCapability.get(player);
        capability.setSkillLevel(RegistrySkills.DEXTERITY.get(), 32);
        capability.setPerkRank(RegistryPerks.IMA_PRACTICED_HANDS.get(), 1);
        double expected = 1.0 + cfg.imaPracticedHandsPercent / 100.0;
        double assisted = ImmersiveApotheosisAPI.assistance(player, Station.REFORGING);
        if (Math.abs(assisted - expected) > 1e-9) throw new GameTestAssertException("with the perk: " + expected + ", got " + assisted);
        boolean before = cfg.enableImmersivePerks;
        try {
            cfg.enableImmersivePerks = false;
            double off = ImmersiveApotheosisAPI.assistance(player, Station.REFORGING);
            if (Math.abs(off - 1.0) > 1e-9) throw new GameTestAssertException("enableImmersivePerks=false makes it inert, got " + off);
        } finally {
            cfg.enableImmersivePerks = before;
        }
        helper.succeed();
    }
}
