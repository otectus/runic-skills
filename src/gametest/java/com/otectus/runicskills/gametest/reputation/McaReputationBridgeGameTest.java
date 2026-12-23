package com.otectus.runicskills.gametest.reputation;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.config.conditions.StandingTierCondition;
import com.otectus.runicskills.config.models.TitleModel;
import com.otectus.runicskills.gametest.MockPlayers;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ReputationFacade;
import com.otectus.runicskills.registry.RegistrySkills;
import com.otectus.runicskills.registry.skill.Skill;
import dev.otectus.mcareputation.api.McaReputationApi;
import dev.otectus.mcareputation.api.ReputationRequest;
import dev.otectus.mcareputation.api.ReputationResult;
import dev.otectus.mcareputation.community.CommunityKey;
import dev.otectus.mcareputation.incident.IncidentVisibility;
import dev.otectus.mcareputation.reputation.ReputationTier;
import dev.otectus.mcareputation.reputation.ReputationTierSet;
import dev.otectus.mcareputation.reputation.ReputationTiers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * End-to-end NeoForge 1.21.1 verification of the MCA: Reputation API v2 bridge (SE-001 / MR-005).
 * Registered only when {@code mcareputation} is loaded ({@code -PreputationProfile=true}).
 */
@PrefixGameTestTemplate(false)
public final class McaReputationBridgeGameTest {

    private McaReputationBridgeGameTest() {}

    @GameTest(template = "empty", templateNamespace = RunicSkills.MOD_ID, batch = "reputation")
    public static void reputationApiV2BridgeActivatesEvaluatesConditionsAndGrantsMilestoneOnce(GameTestHelper helper) {
        if (!ReputationFacade.isActive()) {
            throw new GameTestAssertException(
                    "ReputationFacade is inactive although mcareputation is loaded (API version handshake failed; "
                            + "McaReputationApi.getApiVersion()=" + McaReputationApi.getApiVersion() + ")");
        }

        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        boolean prevEnabled = cfg.enableMcaReputationIntegration;
        List<String> prevSkillIds = cfg.mcaReputationTierSkillIds == null ? null : new ArrayList<>(cfg.mcaReputationTierSkillIds);
        int prevSkillLevels = cfg.mcaReputationTierSkillLevels;

        ServerPlayer player = null;
        try {
            cfg.enableMcaReputationIntegration = true;
            cfg.mcaReputationTierSkillIds = new ArrayList<>(List.of("strength"));
            cfg.mcaReputationTierSkillLevels = 2;

            player = MockPlayers.onlineServerPlayer(helper, "mca_rep_bridge");
            MinecraftServer server = helper.getLevel().getServer();
            Skill strength = RegistrySkills.STRENGTH.get();
            int initialStrength = SkillCapability.get(player).getSkillLevel(strength);

            int acquaintanceIdx = ReputationTiers.getDefault().indexOf("acquaintance");
            if (acquaintanceIdx <= ReputationFacade.ABSENT_TIER_INDEX) {
                throw new GameTestAssertException("expected 'acquaintance' above floor tier, got " + acquaintanceIdx);
            }

            StandingTierCondition beforeCondition = new StandingTierCondition();
            beforeCondition.ProcessVariable("best", player);
            if (beforeCondition.MeetCondition(String.valueOf(acquaintanceIdx), TitleModel.EComparator.GREATER_OR_EQUAL)) {
                throw new GameTestAssertException("fresh player unexpectedly satisfied acquaintance standing condition");
            }

            CommunityKey village = new CommunityKey(ResourceLocation.fromNamespaceAndPath("minecraft", "overworld"), 990_001);
            ResourceLocation source = ResourceLocation.fromNamespaceAndPath("runicskills", "gametest");
            ResourceLocation positiveIncident = ResourceLocation.fromNamespaceAndPath("mcareputation", "raid_repelled");
            ResourceLocation negativeIncident = ResourceLocation.fromNamespaceAndPath("mcareputation", "villager_assaulted");

            ReputationResult rise = McaReputationApi.record(ReputationRequest.builder(
                            server, player.getUUID(), village, positiveIncident, source)
                    .dedupeKey("runicskills:gametest:rise1:" + player.getUUID())
                    .delta(30)
                    .visibility(IncidentVisibility.VILLAGE)
                    .build());
            if (!rise.applied()) {
                throw new GameTestAssertException("first reputation grant did not apply: " + rise.reason());
            }

            StandingTierCondition afterCondition = new StandingTierCondition();
            afterCondition.ProcessVariable("best", player);
            if (!afterCondition.MeetCondition(String.valueOf(acquaintanceIdx), TitleModel.EComparator.GREATER_OR_EQUAL)) {
                throw new GameTestAssertException(
                        "StandingTierCondition did not pass after raising standing to score " + rise.newScore()
                                + " (bestTierIndex=" + ReputationFacade.bestTierIndex(player)
                                + ", expected >= " + acquaintanceIdx + ")");
            }

            int afterFirstCrossing = SkillCapability.get(player).getSkillLevel(strength);
            if (afterFirstCrossing != initialStrength + 2) {
                throw new GameTestAssertException(
                        "ReputationTierChangedEvent should have granted +2 strength on first-time upward crossing "
                                + "(before=" + initialStrength + ", after=" + afterFirstCrossing + ")");
            }

            // Dip back below acquaintance, then re-enter acquaintance: firstTime is false, so no second grant.
            ReputationResult dip = McaReputationApi.record(ReputationRequest.builder(
                            server, player.getUUID(), village, negativeIncident, source)
                    .dedupeKey("runicskills:gametest:dip1:" + player.getUUID())
                    .delta(-20)
                    .visibility(IncidentVisibility.VILLAGE)
                    .build());
            if (!dip.applied()) {
                throw new GameTestAssertException("reputation dip did not apply: " + dip.reason());
            }

            ReputationResult reRise = McaReputationApi.record(ReputationRequest.builder(
                            server, player.getUUID(), village, positiveIncident, source)
                    .dedupeKey("runicskills:gametest:rise2:" + player.getUUID())
                    .delta(20)
                    .visibility(IncidentVisibility.VILLAGE)
                    .build());
            if (!reRise.applied()) {
                throw new GameTestAssertException("second reputation grant did not apply: " + reRise.reason());
            }

            int afterReEntry = SkillCapability.get(player).getSkillLevel(strength);
            if (afterReEntry != initialStrength + 2) {
                throw new GameTestAssertException(
                        "re-entering an already-held tier must not grant milestone levels twice "
                                + "(expected=" + (initialStrength + 2) + ", got=" + afterReEntry + ")");
            }

            // Custom datapack ladder: verify snapshot-based resolution honors renamed tier ids (SE-017).
            Map<ResourceLocation, ReputationTierSet> previousLadders = new LinkedHashMap<>();
            for (ResourceLocation id : ReputationTiers.ids()) {
                ReputationTiers.get(id).ifPresent(set -> previousLadders.put(id, set));
            }
            try {
                ReputationTierSet custom = new ReputationTierSet(List.of(
                        new ReputationTier("outcast", -100, Component.literal("Outcast"), Optional.empty(), 0, 0, Optional.empty()),
                        new ReputationTier("guest", 0, Component.literal("Guest"), Optional.empty(), 0, 0, Optional.empty()),
                        new ReputationTier("citizen", 25, Component.literal("Citizen"), Optional.empty(), 0, 0, Optional.empty()),
                        new ReputationTier("champion", 150, Component.literal("Champion"), Optional.empty(), 0, 0, Optional.empty())));
                ReputationTiers.replaceAll(Map.of(ReputationTiers.DEFAULT_ID, custom));
                int customTierIdx = ReputationFacade.bestTierIndex(player);
                if (customTierIdx != 2) {
                    throw new GameTestAssertException(
                            "expected custom datapack ladder tier 'citizen' (index 2) for score " + reRise.newScore()
                                    + ", got " + customTierIdx);
                }
            } finally {
                ReputationTiers.replaceAll(previousLadders);
            }

            RunicSkills.getLOGGER().info(
                    "REPUTATION_BRIDGE_VERIFIED apiVersion={} active={} score={} strengthBefore={} strengthAfter={}",
                    McaReputationApi.getApiVersion(), ReputationFacade.isActive(),
                    reRise.newScore(), initialStrength, afterReEntry);
            helper.succeed();
        } finally {
            cfg.enableMcaReputationIntegration = prevEnabled;
            cfg.mcaReputationTierSkillIds = prevSkillIds;
            cfg.mcaReputationTierSkillLevels = prevSkillLevels;
            MockPlayers.logOut(player);
        }
    }
}
