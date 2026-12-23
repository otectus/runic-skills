package com.otectus.runicskills.handler;

import com.otectus.runicskills.integration.lock.GateRule;
import com.otectus.runicskills.integration.lock.GateSource;
import com.otectus.runicskills.integration.lock.GateTarget;
import com.otectus.runicskills.integration.lock.LockAction;
import com.otectus.runicskills.network.packet.client.ConfigSyncCP;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TypedBlockDisplayResolutionTest {

    private static ResourceLocation rl(String namespace, String path) {
        return new ResourceLocation(namespace, path);
    }

    @Test
    void displayKeyPreservesBareIdsOutsideTypedBlockRules() {
        ResourceLocation kettle = rl("immersive_brewing", "brewers_kettle");
        ResourceLocation gun = rl("scorched_guns", "flintlock");
        ResourceLocation spell = rl("irons_spellbooks", "fireball");

        assertEquals("block:immersive_brewing:brewers_kettle#interact_block",
                HandlerSkill.displayKey(GateTarget.block(kettle), LockAction.INTERACT_BLOCK));
        assertEquals("block:immersive_brewing:brewers_kettle",
                HandlerSkill.displayKey(GateTarget.block(kettle), null));
        assertEquals("scorched_guns:flintlock",
                HandlerSkill.displayKey(GateTarget.item(gun), LockAction.USE));
        assertEquals("irons_spellbooks:fireball",
                HandlerSkill.displayKey(GateTarget.spell(spell), LockAction.CAST));
        assertEquals("scorched_guns:flintlock",
                HandlerSkill.displayKey(GateTarget.legacy("scorched_guns:flintlock"), LockAction.USE));
    }

    @Test
    void resolvesTypedBlockRequirementsForOverlayAndTooltipWithoutPollutingUntypedRules() {
        ResourceLocation kettle = rl("immersive_brewing", "brewers_kettle");
        ResourceLocation alembic = rl("immersive_brewing", "alembic");
        ResourceLocation mortar = rl("immersive_brewing", "apothecary_mortar");
        ResourceLocation multiAction = rl("examplemod", "dual_station");

        GateRule kettleRule = GateRule.requiring(
                GateTarget.block(kettle),
                Set.of(LockAction.INTERACT_BLOCK),
                Map.of("wisdom", 4, "intelligence", 4),
                GateSource.EXPLICIT_RULE,
                "runecraft:brewers_kettle_operate",
                GateRule.SCALING_REFERENCE_32,
                1.0);
        GateRule alembicRule = GateRule.requiring(
                GateTarget.block(alembic),
                Set.of(LockAction.INTERACT_BLOCK),
                Map.of("wisdom", 10, "magic", 10, "intelligence", 10),
                GateSource.EXPLICIT_RULE,
                "runecraft:alembic_operate",
                GateRule.SCALING_REFERENCE_32,
                1.0);
        GateRule mortarAllow = GateRule.allow(
                GateTarget.block(mortar),
                Set.of(LockAction.INTERACT_BLOCK),
                GateSource.EXPLICIT_RULE,
                "runecraft:apothecary_mortar_allow");
        GateRule interactDual = GateRule.requiring(
                GateTarget.block(multiAction),
                Set.of(LockAction.INTERACT_BLOCK),
                Map.of("building", 6),
                GateSource.EXPLICIT_RULE,
                "example:dual_interact",
                GateRule.SCALING_ABSOLUTE,
                1.0);
        GateRule mineDual = GateRule.requiring(
                GateTarget.block(multiAction),
                Set.of(LockAction.MINE_BLOCK),
                Map.of("strength", 12),
                GateSource.EXPLICIT_RULE,
                "example:dual_mine",
                GateRule.SCALING_ABSOLUTE,
                1.0);

        HandlerSkill.Snapshot snapshot = new HandlerSkill.Snapshot(
                1L,
                Map.of(),
                Map.of(),
                List.of(),
                new byte[0],
                List.of(kettleRule, alembicRule, mortarAllow, interactDual, mineDual));

        assertTrue(snapshot.rules().isEmpty(), "typed block rules must stay out of untyped rules()");

        assertEquals(Optional.of(kettleRule),
                snapshot.displayRule("block:immersive_brewing:brewers_kettle#interact_block", true));
        assertEquals(Optional.of(kettleRule),
                snapshot.displayRule("immersive_brewing:brewers_kettle", true));
        assertEquals(Optional.of(alembicRule),
                snapshot.displayRuleForBlock(alembic, true));
        assertEquals(Optional.empty(),
                snapshot.displayRuleForBlock(mortar, true), "explicit allow must suppress warning and tooltip");

        assertEquals(Optional.of(interactDual),
                snapshot.displayRule("block:examplemod:dual_station#interact_block", true));
        assertEquals(Optional.of(mineDual),
                snapshot.displayRule("block:examplemod:dual_station#mine_block", true));
    }

    @Test
    void configSyncPreservesTypedBlockInteractRuleForClientDisplay() {
        ResourceLocation smithingTable = rl("immersive_smithing", "smithing_table");
        GateRule stationRule = GateRule.requiring(
                GateTarget.block(smithingTable),
                Set.of(LockAction.INTERACT_BLOCK),
                Map.of("tinkering", 6),
                GateSource.CURATED_PROFILE,
                "immersive:smithing_table",
                GateRule.SCALING_ABSOLUTE,
                1.0);

        ConfigSyncCP outbound = new ConfigSyncCP(1L, 0, 1, List.of(), new byte[0], List.of(stationRule));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        outbound.toBytes(buf);
        ConfigSyncCP inbound = new ConfigSyncCP(buf);

        HandlerSkill.Snapshot clientView = new HandlerSkill.Snapshot(
                1L, Map.of(), Map.of(), List.of(), new byte[0], inbound.gates());
        assertEquals(Optional.of(stationRule), clientView.displayRuleForBlock(smithingTable, true));
        assertTrue(clientView.rules().isEmpty());
    }

    @Test
    void builtInDefaultRanksBelowDatapackGateRulesWhileManualStaysHighest() {
        ResourceLocation brewingStand = rl("minecraft", "brewing_stand");
        ResourceLocation ironSword = rl("minecraft", "iron_sword");
        ResourceLocation anvil = rl("minecraft", "anvil");
        ResourceLocation shield = rl("minecraft", "shield");

        GateRule builtInBrewing = GateRule.requiring(
                GateTarget.legacy("minecraft:brewing_stand"),
                Set.of(),
                Map.of("wisdom", 12, "magic", 12, "intelligence", 12),
                GateSource.fromLegacySource("built_in_default"),
                "built_in_default",
                GateRule.SCALING_ABSOLUTE,
                1.0);
        GateRule datapackBrewing = GateRule.requiring(
                GateTarget.block(brewingStand),
                Set.of(LockAction.INTERACT_BLOCK),
                Map.of("wisdom", 6),
                GateSource.EXPLICIT_RULE,
                "runecraft:brewing_stand_operate",
                GateRule.SCALING_ABSOLUTE,
                1.0);

        GateRule builtInSword = GateRule.requiring(
                GateTarget.legacy("minecraft:iron_sword"),
                Set.of(),
                Map.of("strength", 8),
                GateSource.fromLegacySource("built_in_default"),
                "built_in_default",
                GateRule.SCALING_ABSOLUTE,
                1.0);
        GateRule datapackSwordAllow = GateRule.allow(
                GateTarget.item(ironSword),
                Set.of(LockAction.USE),
                GateSource.EXPLICIT_RULE,
                "runecraft:iron_sword_allow");

        GateRule manualAnvil = GateRule.requiring(
                GateTarget.legacy("minecraft:anvil"),
                Set.of(),
                Map.of("building", 20),
                GateSource.fromLegacySource("manual"),
                "manual",
                GateRule.SCALING_ABSOLUTE,
                1.0);
        GateRule datapackAnvil = GateRule.requiring(
                GateTarget.block(anvil),
                Set.of(LockAction.INTERACT_BLOCK),
                Map.of("building", 4),
                GateSource.EXPLICIT_RULE,
                "runecraft:anvil_override",
                GateRule.SCALING_ABSOLUTE,
                1.0);

        GateRule builtInShield = GateRule.requiring(
                GateTarget.legacy("minecraft:shield"),
                Set.of(),
                Map.of("endurance", 2),
                GateSource.fromLegacySource("built_in_default"),
                "built_in_default",
                GateRule.SCALING_ABSOLUTE,
                1.0);
        GateRule inferredShield = GateRule.requiring(
                GateTarget.item(shield),
                Set.of(LockAction.USE),
                Map.of("endurance", 14),
                GateSource.INFERENCE,
                "inference:shield",
                GateRule.SCALING_ABSOLUTE,
                0.8);

        HandlerSkill.Snapshot snapshot = new HandlerSkill.Snapshot(
                1L,
                Map.of(),
                Map.of(),
                List.of(),
                new byte[0],
                List.of(datapackBrewing, builtInBrewing, datapackSwordAllow, builtInSword,
                        datapackAnvil, manualAnvil, inferredShield, builtInShield));

        // Datapack block rule beats unmodified built_in_default.
        assertEquals(datapackBrewing,
                snapshot.typedVerdict(GateTarget.block(brewingStand), LockAction.INTERACT_BLOCK).rule());
        assertEquals(GateSource.EXPLICIT_RULE, snapshot.sourceOf(GateTarget.block(brewingStand)));
        assertEquals(Optional.of(datapackBrewing), snapshot.displayRuleForBlock(brewingStand, true));

        // Datapack item allow beats unmodified built_in_default (and suppresses untyped display).
        assertEquals(datapackSwordAllow,
                snapshot.typedVerdict(GateTarget.item(ironSword), LockAction.USE).rule());
        assertEquals(GateSource.EXPLICIT_RULE, snapshot.sourceOf(GateTarget.item(ironSword)));
        assertEquals(Optional.empty(), snapshot.displayRule("minecraft:iron_sword", true));

        // Operator-authored manual entry stays above datapack rules.
        assertEquals(manualAnvil,
                snapshot.typedVerdict(GateTarget.block(anvil), LockAction.INTERACT_BLOCK).rule());
        assertEquals(Optional.of(manualAnvil), snapshot.displayRuleForBlock(anvil, true));

        // Unmodified built_in_default still outranks inference/generators.
        assertEquals(builtInShield,
                snapshot.typedVerdict(GateTarget.item(shield), LockAction.USE).rule());
    }
}
