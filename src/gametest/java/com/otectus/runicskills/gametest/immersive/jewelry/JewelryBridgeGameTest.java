package com.otectus.runicskills.gametest.immersive.jewelry;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.ImmersiveJewelryAPI;
import com.otectus.immersivejewelry.api.event.JewelryCraftedEvent;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.api.jewelry.MetalRef;
import com.otectus.immersivejewelry.api.jewelry.SettingDefect;
import com.otectus.immersivejewelry.jewelry.JewelryFactory;
import com.otectus.immersivejewelry.quality.Workmanship;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.gametest.MockPlayers;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.immersive.jewelry.ImmersiveJewelryRequirementResolver;
import com.otectus.runicskills.integration.lock.LockAction;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistrySkills;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** The jewelry requirement profile, the wear gate through the sister API, and the setting perks on the crafted event. */
// Registered by ImmersiveGameTests only when the mod is present; no @GameTestHolder, or Forge's
// annotation scan would load this class (and the Immersive types it names) in every profile.
@PrefixGameTestTemplate(false)
public class JewelryBridgeGameTest {

    private static JewelryData piece(String form, String metal, float setting, Set<SettingDefect> defects) {
        MetalRef ref = new MetalRef(new ResourceLocation("minecraft", metal), null, -1);
        return new JewelryData(ImmersiveJewelry.id(form), ref, List.of(), null, null, 0.6F, setting, 0.6F, 1F, 0, defects, null, false, null);
    }

    @GameTest(template = "empty", templateNamespace = RunicSkills.MOD_ID)
    public static void requirementsGrowWithFormAndMetalButNeverWithGrade(GameTestHelper helper) {
        Map<String, Integer> copperRing = ImmersiveJewelryRequirementResolver.requirements(piece("ring", "copper", 0.5F, Set.of()), null);
        Map<String, Integer> goldCirclet = ImmersiveJewelryRequirementResolver.requirements(piece("circlet", "gold", 0.5F, Set.of()), null);
        Map<String, Integer> masterworkRing = ImmersiveJewelryRequirementResolver.requirements(piece("ring", "copper", 1F, Set.of()), null);
        if (copperRing.get("fortune") >= goldCirclet.get("fortune")) throw new GameTestAssertException("a gold circlet asks more than a copper ring: " + copperRing + " vs " + goldCirclet);
        if (!copperRing.equals(masterworkRing)) throw new GameTestAssertException("the grade never adds: " + copperRing + " vs " + masterworkRing);
        if (copperRing.get("fortune") < 2) throw new GameTestAssertException("the floor is 2");
        GemData epic = GemData.rough(ImmersiveJewelry.id("diamond"), 1F, 0.5F, 0.1F);
        Map<String, Integer> withStone = ImmersiveJewelryRequirementResolver.requirements(ImmersiveJewelry.id("ring"),
                new MetalRef(new ResourceLocation("minecraft", "copper"), null, -1), epic, com.otectus.immersivejewelry.data.JewelryDefinitions.server());
        if (withStone.get("fortune") < copperRing.get("fortune")) throw new GameTestAssertException("a stone never lowers the requirement");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = RunicSkills.MOD_ID)
    public static void theWearGateAndTheStackRuleAgree(GameTestHelper helper) {
        ServerPlayer wearer = MockPlayers.connectedServerPlayer(helper, "wearer");
        JewelryData data = piece("circlet", "netherite", 0.5F, Set.of());
        ItemStack circlet = JewelryFactory.stack(data);
        SkillCapability capability = SkillCapability.get(wearer);
        capability.setSkillLevel(RegistrySkills.FORTUNE.get(), 0);
        capability.setSkillLevel(RegistrySkills.MAGIC.get(), 0);
        if (ImmersiveJewelryAPI.mayWear(wearer, circlet)) throw new GameTestAssertException("a novice may not wear a netherite circlet");
        if (capability.canUseItemSilent(wearer, circlet, LockAction.EQUIP)) throw new GameTestAssertException("the stack rule refuses the same piece");
        capability.setSkillLevel(RegistrySkills.FORTUNE.get(), 32);
        capability.setSkillLevel(RegistrySkills.MAGIC.get(), 32);
        if (!ImmersiveJewelryAPI.mayWear(wearer, circlet)) throw new GameTestAssertException("a master may wear it");
        if (!capability.canUseItemSilent(wearer, circlet, LockAction.EQUIP)) throw new GameTestAssertException("and the stack rule allows it");
        if (!capability.canUseItemSilent(wearer, circlet, LockAction.CRAFT)) throw new GameTestAssertException("CRAFT and TAKE never trap a finished piece");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = RunicSkills.MOD_ID)
    public static void settingPerksRefineAFreshlySetPiece(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        ServerPlayer jeweler = MockPlayers.connectedServerPlayer(helper, "jeweler");
        SkillCapability capability = SkillCapability.get(jeweler);
        capability.setSkillLevel(RegistrySkills.TINKERING.get(), 32);
        capability.setPerkRank(RegistryPerks.IMJ_STEADY_SETTING.get(), 1);
        capability.setPerkRank(RegistryPerks.IMJ_FLAWLESS_PRONG.get(), 1);
        JewelryData data = piece("ring", "gold", 0.50F, Set.of(SettingDefect.LOOSE));
        ItemStack ring = JewelryFactory.stack(data);
        int percent = cfg.imjFlawlessProngPercent;
        try {
            cfg.imjFlawlessProngPercent = 100;
            MinecraftForge.EVENT_BUS.post(new JewelryCraftedEvent(jeweler, ring, data, BlockPos.ZERO));
        } finally {
            cfg.imjFlawlessProngPercent = percent;
        }
        JewelryData after = JewelryData.get(ring).orElseThrow();
        float expected = Math.min(1F, 0.50F + cfg.imjSteadySettingHundredths / 100F);
        if (Math.abs(after.settingQuality() - expected) > 1e-4) throw new GameTestAssertException("Steady Setting: " + expected + ", got " + after.settingQuality());
        if (!after.defects().isEmpty()) throw new GameTestAssertException("Flawless Prong at 100% removed the defect");
        // Workmanship is Immersive Jewelry's own weighted formula over the three qualities, recomputed
        // from the raised setting; the fixture's literal 0.6 is not what that formula gives these inputs.
        float recomputed = Workmanship.compute(data.smithingQuality(), data.cutQuality(), expected);
        float untouched = Workmanship.compute(data.smithingQuality(), data.cutQuality(), data.settingQuality());
        if (Math.abs(after.workmanship() - recomputed) > 1e-4 || after.workmanship() <= untouched) {
            throw new GameTestAssertException("Workmanship recomputed from the raised setting: " + recomputed + ", got " + after.workmanship());
        }
        helper.succeed();
    }
}
