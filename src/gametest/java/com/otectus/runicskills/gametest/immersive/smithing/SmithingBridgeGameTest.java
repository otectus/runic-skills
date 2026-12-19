package com.otectus.runicskills.gametest.immersive.smithing;

import com.otectus.immersivesmithing.api.ImmersiveSmithingAPI;
import com.otectus.immersivesmithing.api.SmithingStation;
import com.otectus.immersivesmithing.api.event.ItemSmithedEvent;
import com.otectus.immersivesmithing.quality.QualityData;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.util.ItemBonusTags;
import com.otectus.runicskills.gametest.MockPlayers;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.immersive.ImmersiveGateReasons;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistrySkills;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

/** The quench bridge, the cost and time adapters and the recipe gate, driven with the real events and API. */
// Registered by ImmersiveGameTests only when the mod is present; no @GameTestHolder, or Forge's
// annotation scan would load this class (and the Immersive types it names) in every profile.
@PrefixGameTestTemplate(false)
public class SmithingBridgeGameTest {
    private static final ResourceLocation RECIPE = new ResourceLocation("immersive_smithing", "test/sword");
    private static final ResourceLocation FAMILY = new ResourceLocation("immersive_smithing", "iron");

    private static ServerPlayer smith(GameTestHelper helper, String name, int tinkering) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, name);
        SkillCapability capability = SkillCapability.get(player);
        capability.setSkillLevel(RegistrySkills.TINKERING.get(), tinkering);
        capability.setSkillLevel(RegistrySkills.DEXTERITY.get(), tinkering);
        capability.setSkillLevel(RegistrySkills.INTELLIGENCE.get(), tinkering);
        return player;
    }

    private static ItemStack quench(GameTestHelper helper, ServerPlayer smith, QualityData quality) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        quality.apply(sword);
        MinecraftForge.EVENT_BUS.post(new ItemSmithedEvent(smith, sword, quality, RECIPE, FAMILY, 18, helper.absolutePos(BlockPos.ZERO)));
        return sword;
    }

    @GameTest(template = "empty", templateNamespace = RunicSkills.MOD_ID)
    public static void temperPerksRaiseScoresAndLeaveFaultyWorkAlone(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        ServerPlayer smith = smith(helper, "temper_smith", 32);
        SkillCapability capability = SkillCapability.get(smith);
        capability.setPerkRank(RegistryPerks.IMS_TRUE_TEMPER.get(), 1);
        capability.setPerkRank(RegistryPerks.IMS_KEEN_EDGE.get(), 1);

        QualityData sound = QualityData.get(quench(helper, smith, new QualityData(60, 50, false))).orElseThrow();
        if (sound.forgeScore() != 60 + cfg.imsTrueTemperPoints || sound.anvilScore() != 50 + cfg.imsKeenEdgePoints) {
            throw new GameTestAssertException("True Temper and Keen Edge add their points: " + sound);
        }
        QualityData capped = QualityData.get(quench(helper, smith, new QualityData(100, 98, false))).orElseThrow();
        if (capped.forgeScore() != 100 || capped.anvilScore() != 100) throw new GameTestAssertException("scores clamp at 100: " + capped);

        int second = cfg.imsSecondHeatPercent;
        try {
            cfg.imsSecondHeatPercent = 0;
            QualityData faulty = QualityData.get(quench(helper, smith, new QualityData(40, 40, true))).orElseThrow();
            if (!faulty.faulty() || faulty.forgeScore() != 40) throw new GameTestAssertException("a Faulty piece is not tempered: " + faulty);
            cfg.imsSecondHeatPercent = 100;
            capability.setPerkRank(RegistryPerks.IMS_SECOND_HEAT.get(), 1);
            QualityData rescued = QualityData.get(quench(helper, smith, new QualityData(40, 40, true))).orElseThrow();
            if (rescued.faulty()) throw new GameTestAssertException("Second Heat at 100% rescues a Faulty piece");
            if (rescued.forgeScore() != 40 + cfg.imsTrueTemperPoints) throw new GameTestAssertException("a rescued piece is then tempered: " + rescued);
        } finally {
            cfg.imsSecondHeatPercent = second;
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = RunicSkills.MOD_ID)
    public static void aQuenchPaysTheCraftingPerksAndExperience(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        ServerPlayer smith = smith(helper, "xp_smith", 32);
        SkillCapability capability = SkillCapability.get(smith);
        capability.setPerkRank(RegistryPerks.TINKERS_TOUCH.get(), 1);
        long orbsBefore = helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(6)).size();
        ItemStack sword = quench(helper, smith, new QualityData(80, 80, false));
        if (ItemBonusTags.read(sword, ItemBonusTags.BONUS_DURABILITY) <= 0) {
            throw new GameTestAssertException("Tinker's Touch stamps a quenched piece as it stamps a crafted one");
        }
        long orbsAfter = helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(6)).size();
        if (cfg.immersiveSmithingExperience > 0 && orbsAfter <= orbsBefore) throw new GameTestAssertException("a sound quench awards experience");
        int faultyBefore = helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(6)).size();
        int percent = cfg.imsSecondHeatPercent;
        try {
            cfg.imsSecondHeatPercent = 0;
            quench(helper, smith, new QualityData(80, 80, true));
        } finally {
            cfg.imsSecondHeatPercent = percent;
        }
        if (helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(6)).size() != faultyBefore) {
            throw new GameTestAssertException("Faulty work pays no experience");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = RunicSkills.MOD_ID)
    public static void costAndTimeAdaptersFollowThePerks(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        ServerPlayer smith = smith(helper, "frugal_smith", 32);
        SmithingRecipe recipe = new SmithingRecipe(RECIPE, FAMILY, 18, List.of(), new ItemStack(Items.IRON_SWORD),
                new ResourceLocation("immersive_smithing", "blade"), null, false, null);
        if (ImmersiveSmithingAPI.metalUnits(smith, recipe) != 18) throw new GameTestAssertException("no perk: the recipe's units");
        if (ImmersiveSmithingAPI.assistedTimeMs(smith, SmithingStation.FORGE, 30_000) != 30_000) throw new GameTestAssertException("no perk: base time");
        SkillCapability capability = SkillCapability.get(smith);
        capability.setPerkRank(RegistryPerks.IMS_FRUGAL_SMITH.get(), 1);
        capability.setPerkRank(RegistryPerks.IMS_PATIENT_GRINDER.get(), 1);
        capability.setPerkRank(RegistryPerks.IMS_STEADY_HAMMER.get(), 1);
        int expectedUnits = Math.max(1, 18 - (int) Math.floor(18 * cfg.imsFrugalSmithPercent / 100.0));
        if (ImmersiveSmithingAPI.metalUnits(smith, recipe) != expectedUnits) {
            throw new GameTestAssertException("Frugal Smith charges " + expectedUnits + ", got " + ImmersiveSmithingAPI.metalUnits(smith, recipe));
        }
        if (ImmersiveSmithingAPI.refinementLevelCost(smith, new ItemStack(Items.IRON_SWORD), 3) != Math.max(0, 3 - cfg.imsPatientGrinderLevels)) {
            throw new GameTestAssertException("Patient Grinder takes levels off a refinement");
        }
        int expectedMs = (int) Math.round(30_000 * Math.min(ImmersiveSmithingAPI.assistSources().isEmpty() ? 1.0 : 1.0 + cfg.imsSteadyHammerPercent / 100.0,
                Math.max(1.0, com.otectus.immersivesmithing.config.ServerConfig.get(com.otectus.immersivesmithing.config.ServerConfig.MAX_ASSIST_TIME_MULTIPLIER))));
        if (ImmersiveSmithingAPI.assistedTimeMs(smith, SmithingStation.ANVIL, 30_000) != expectedMs) {
            throw new GameTestAssertException("Steady Hammer lengthens the session to " + expectedMs + ", got "
                    + ImmersiveSmithingAPI.assistedTimeMs(smith, SmithingStation.ANVIL, 30_000));
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = RunicSkills.MOD_ID)
    public static void theRecipeGateRefusesOnlyWhatTheSmithCouldNotUse(GameTestHelper helper) {
        ServerPlayer smith = smith(helper, "gated_smith", 0);
        SmithingRecipe sword = new SmithingRecipe(RECIPE, FAMILY, 18, List.of(), new ItemStack(Items.IRON_SWORD),
                new ResourceLocation("immersive_smithing", "blade"), null, false, null);
        // An ungated result is always allowed, whatever the smith's levels.
        Optional<Component> plain = ImmersiveGateReasons.craftDenial(smith, new ItemStack(Items.STICK));
        if (plain.isPresent()) throw new GameTestAssertException("an ungated item is never refused: " + plain.get().getString());
        Optional<Component> viaGate = ImmersiveSmithingAPI.recipeDenial(smith, sword);
        Optional<Component> direct = ImmersiveGateReasons.craftDenial(smith, sword.result());
        if (viaGate.isPresent() != direct.isPresent()) {
            throw new GameTestAssertException("the registered gate answers exactly what Runic's CRAFT rule answers");
        }
        if (direct.isPresent() && !direct.get().getString().contains("requires")) {
            throw new GameTestAssertException("a refusal names the requirement: " + direct.get().getString());
        }
        helper.succeed();
    }
}
