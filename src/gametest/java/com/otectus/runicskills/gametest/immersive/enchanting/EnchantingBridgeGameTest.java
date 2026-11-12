package com.otectus.runicskills.gametest.immersive.enchanting;

import com.otectus.immersiveenchanting.api.ApplyResult;
import com.otectus.immersiveenchanting.api.CostSnapshot;
import com.otectus.immersiveenchanting.api.DifficultyScale;
import com.otectus.immersiveenchanting.api.ItemFingerprint;
import com.otectus.immersiveenchanting.api.OfferSnapshot;
import com.otectus.immersiveenchanting.api.RitualSessionView;
import com.otectus.immersiveenchanting.api.event.RitualPlanEvent;
import com.otectus.immersiveenchanting.api.event.RitualResultEvent;
import com.otectus.immersiveenchanting.ritual.OutcomeBand;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.gametest.MockPlayers;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.immersive.enchanting.RitualTierGate;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistrySkills;
import com.otectus.runicskills.registry.perks.Perk;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** The ritual bridge on the real plan and result events: difficulty relief, the tier gate and the refunds. */
// Registered by ImmersiveGameTests only when the mod is present; no @GameTestHolder, or Forge's
// annotation scan would load this class (and the Immersive types it names) in every profile.
@PrefixGameTestTemplate(false)
public class EnchantingBridgeGameTest {
    private static final ResourceLocation ADAPTER = new ResourceLocation("immersive_enchanting", "vanilla");

    private static OfferSnapshot offer(int displayed) {
        return new OfferSnapshot(900, 2, displayed, new CostSnapshot(3, 0, 3, displayed), null, 0,
                List.of(new EnchantmentInstance(Enchantments.SHARPNESS, 1)), ItemFingerprint.EMPTY, 0, DifficultyScale.VANILLA, false, null);
    }

    private static ServerPlayer caster(GameTestHelper helper, String name, int level) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, name);
        SkillCapability capability = SkillCapability.get(player);
        for (String skill : List.of("strength", "constitution", "dexterity", "endurance", "fortune", "intelligence", "magic", "building", "wisdom", "tinkering")) {
            capability.setSkillLevel(RegistrySkills.getSkill(skill), level);
        }
        return player;
    }

    private static RitualSessionView view(ServerPlayer player, OfferSnapshot snapshot, int containerId) {
        UUID id = UUID.randomUUID();
        return new RitualSessionView() {
            @Override public UUID sessionId() { return id; }
            @Override public UUID playerId() { return player.getUUID(); }
            @Override public ResourceLocation adapterId() { return ADAPTER; }
            @Override public int containerId() { return containerId; }
            @Override public int offerIndex() { return 2; }
            @Override public OfferSnapshot snapshot() { return snapshot; }
            @Override public double complexity() { return 50; }
            @Override public int tier() { return 2; }
            @Override public long patternSeed() { return 1; }
            @Override public ResourceLocation patternSetId() { return new ResourceLocation("immersive_enchanting", "default"); }
        };
    }

    @GameTest(template = "empty", templateNamespace = RunicSkills.MOD_ID)
    public static void bandsFollowTheOffersShareOfFullPower(GameTestHelper helper) {
        if (RitualTierGate.band(0, 30) != 0 || RitualTierGate.band(5, 30) != 1 || RitualTierGate.band(15, 30) != 3
                || RitualTierGate.band(30, 30) != 5 || RitualTierGate.band(80, 50) != 5 || RitualTierGate.band(10, 50) != 1) {
            throw new GameTestAssertException("band arithmetic: " + RitualTierGate.band(5, 30) + " " + RitualTierGate.band(15, 30) + " " + RitualTierGate.band(30, 30));
        }
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        if (RitualTierGate.reviewedLevelFor(5) != cfg.immersiveRitualBand5MagicLevel || RitualTierGate.reviewedLevelFor(0) != cfg.immersiveRitualBand0MagicLevel) {
            throw new GameTestAssertException("reviewed levels read the configuration");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = RunicSkills.MOD_ID)
    public static void attunedHandsEasesAndTheTierGateDeniesTheUnready(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        ServerPlayer master = caster(helper, "master_caster", 32);
        Perk attuned = RegistryPerks.IME_ATTUNED_HANDS.get();
        SkillCapability.get(master).setPerkRank(attuned, attuned.getMaxRank());
        RitualPlanEvent eased = new RitualPlanEvent(master, ADAPTER, offer(30), true);
        MinecraftForge.EVENT_BUS.post(eased);
        double expected = Math.max(0.25, 1.0 - attuned.getMaxRank() * cfg.imeAttunedHandsPercentPerRank / 100.0);
        if (Math.abs(eased.getDifficultyMultiplier() - expected) > 1e-9) {
            throw new GameTestAssertException("Attuned Hands at rank " + attuned.getMaxRank() + ": " + expected + ", got " + eased.getDifficultyMultiplier());
        }
        if (eased.isDenied()) throw new GameTestAssertException("a master is not denied a full-power offer");

        ServerPlayer novice = caster(helper, "novice_caster", 0);
        RitualPlanEvent denied = new RitualPlanEvent(novice, ADAPTER, offer(30), false);
        MinecraftForge.EVENT_BUS.post(denied);
        boolean gated = cfg.immersiveRitualTierGates && cfg.enableItemLocks && cfg.immersiveRitualBand5MagicLevel > 0;
        if (denied.isDenied() != gated) throw new GameTestAssertException("a novice on a full-power offer denied=" + denied.isDenied() + " expected " + gated);
        if (gated && !denied.getDenial().getString().contains(String.valueOf(
                com.otectus.runicskills.common.perk.ScaledRequirement.forConfiguredCap(cfg.immersiveRitualBand5MagicLevel)))) {
            throw new GameTestAssertException("the denial names the level: " + denied.getDenial().getString());
        }
        RitualPlanEvent cheap = new RitualPlanEvent(novice, ADAPTER, offer(1), false);
        MinecraftForge.EVENT_BUS.post(cheap);
        if (cheap.isDenied() && cfg.immersiveRitualBand0MagicLevel == 0) throw new GameTestAssertException("band 0 is ungated by default");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = RunicSkills.MOD_ID)
    public static void thriftyRitualRefundsAFailureAndTheLoreRefundsASuccess(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        ServerPlayer player = caster(helper, "thrifty_caster", 32);
        SkillCapability capability = SkillCapability.get(player);
        capability.setPerkRank(RegistryPerks.IME_THRIFTY_RITUAL.get(), 1);
        player.experienceLevel = 10;
        OfferSnapshot snapshot = offer(30);
        int percent = cfg.imeThriftyRitualPercent;
        try {
            cfg.imeThriftyRitualPercent = 100;
            MinecraftForge.EVENT_BUS.post(new RitualResultEvent.Post(player, view(player, snapshot, 900), OutcomeBand.FAILED, 20,
                    snapshot.plannedEnchantments(), List.of(), ApplyResult.applied(ItemStack.EMPTY, 3, 0, 3, true)));
        } finally {
            cfg.imeThriftyRitualPercent = percent;
        }
        if (player.experienceLevel != 13) throw new GameTestAssertException("Thrifty Ritual at 100% returns the three levels, have " + player.experienceLevel);
        if (player.getInventory().countItem(Items.LAPIS_LAZULI) != 3) throw new GameTestAssertException("and the three lapis");

        capability.setPerkRank(RegistryPerks.ELDER_KNOWLEDGE.get(), 1);
        int before = player.experienceLevel;
        int elder = (int) cfg.elderKnowledgePercent;
        try {
            cfg.elderKnowledgePercent = 100;
            MinecraftForge.EVENT_BUS.post(new RitualResultEvent.Post(player, view(player, snapshot, 900), OutcomeBand.STABLE, 85,
                    snapshot.plannedEnchantments(), snapshot.plannedEnchantments(), ApplyResult.applied(new ItemStack(Items.DIAMOND_SWORD), 3, 0, 3, true)));
        } finally {
            cfg.elderKnowledgePercent = elder;
        }
        if (player.experienceLevel != before + 3) throw new GameTestAssertException("Elder Knowledge pays on a ritual that bound: expected " + (before + 3) + ", have " + player.experienceLevel);
        helper.succeed();
    }
}
