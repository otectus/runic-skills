package com.otectus.runicskills.gametest.immersive.tanning;

import com.otectus.immersivetanning.api.ImmersiveTanningAPI;
import com.otectus.immersivetanning.api.event.HideFleshedEvent;
import com.otectus.immersivetanning.api.event.LeatherworkStitchedEvent;
import com.otectus.immersivetanning.hide.HideData;
import com.otectus.immersivetanning.hide.HideSize;
import com.otectus.immersivetanning.leather.Finish;
import com.otectus.immersivetanning.registry.ModItems;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.util.ItemBonusTags;
import com.otectus.runicskills.gametest.MockPlayers;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistrySkills;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** The fleshing and stitching bridge and the fleshing time adapter, driven with the real 1.1.0 events and API. */
// Registered by ImmersiveGameTests only when the mod is present; no @GameTestHolder, or Forge's
// annotation scan would load this class (and the Immersive types it names) in every profile.
@PrefixGameTestTemplate(false)
public class TanningBridgeGameTest {

    private static ServerPlayer tanner(GameTestHelper helper, String name) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, name);
        SkillCapability capability = SkillCapability.get(player);
        capability.setSkillLevel(RegistrySkills.TINKERING.get(), 32);
        capability.setSkillLevel(RegistrySkills.FORTUNE.get(), 32);
        capability.setSkillLevel(RegistrySkills.DEXTERITY.get(), 32);
        return player;
    }

    @GameTest(template = "empty", templateNamespace = RunicSkills.MOD_ID)
    public static void fleshingAndStitchingPerksRaiseTheScores(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        ServerPlayer tanner = tanner(helper, "tanner");
        HideFleshedEvent plain = new HideFleshedEvent(tanner, HideData.raw(HideSize.MEDIUM, null), 60, BlockPos.ZERO, false);
        MinecraftForge.EVENT_BUS.post(plain);
        if (plain.getScore() != 60) throw new GameTestAssertException("no perk: the score is untouched, got " + plain.getScore());

        SkillCapability capability = SkillCapability.get(tanner);
        capability.setPerkRank(RegistryPerks.IMT_CLEAN_FLESH.get(), 1);
        capability.setPerkRank(RegistryPerks.IMT_TIGHT_STITCH.get(), 1);
        capability.setPerkRank(RegistryPerks.TINKERS_TOUCH.get(), 1);
        HideFleshedEvent fleshed = new HideFleshedEvent(tanner, HideData.raw(HideSize.MEDIUM, null), 60, BlockPos.ZERO, false);
        MinecraftForge.EVENT_BUS.post(fleshed);
        if (fleshed.getScore() != 60 + cfg.imtCleanFleshPoints) throw new GameTestAssertException("Clean Flesh adds its points, got " + fleshed.getScore());

        ItemStack tunic = new ItemStack(Items.LEATHER_CHESTPLATE);
        LeatherworkStitchedEvent stitched = new LeatherworkStitchedEvent(tanner, tunic, new ResourceLocation("immersive_tanning", "test/tunic"),
                Finish.SUPPLE, 80, 70, null, 5, BlockPos.ZERO, false);
        int percent = cfg.imtThriftyCutterPercent;
        try {
            capability.setPerkRank(RegistryPerks.IMT_THRIFTY_CUTTER.get(), 1);
            cfg.imtThriftyCutterPercent = 100;
            MinecraftForge.EVENT_BUS.post(stitched);
        } finally {
            cfg.imtThriftyCutterPercent = percent;
        }
        if (stitched.getWorkmanship() != 70 + cfg.imtTightStitchPoints) throw new GameTestAssertException("Tight Stitch adds its points, got " + stitched.getWorkmanship());
        if (ItemBonusTags.read(tunic, ItemBonusTags.BONUS_DURABILITY) <= 0) throw new GameTestAssertException("Tinker's Touch stamps a stitched piece");
        if (tanner.getInventory().countItem(ModItems.LEATHER_SCRAPS.get()) != 5) {
            throw new GameTestAssertException("Thrifty Cutter at 100% refunds one scrap per leather used, got " + tanner.getInventory().countItem(ModItems.LEATHER_SCRAPS.get()));
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = RunicSkills.MOD_ID)
    public static void sureHandLengthensFleshingThroughTheAssistSource(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        ServerPlayer tanner = tanner(helper, "sure_hand");
        if (ImmersiveTanningAPI.assistedFleshingMs(tanner, 25_000) != 25_000) throw new GameTestAssertException("no perk: base time");
        SkillCapability.get(tanner).setPerkRank(RegistryPerks.IMT_SURE_HAND.get(), 1);
        double ceiling = com.otectus.immersivetanning.config.ServerConfig.get(com.otectus.immersivetanning.config.ServerConfig.MAX_ASSIST_TIME_MULTIPLIER);
        int expected = (int) Math.round(25_000 * Math.min(ceiling, 1.0 + cfg.imtSureHandPercent / 100.0));
        int actual = ImmersiveTanningAPI.assistedFleshingMs(tanner, 25_000);
        if (actual != expected) throw new GameTestAssertException("Sure Hand: " + expected + ", got " + actual);
        helper.succeed();
    }
}
