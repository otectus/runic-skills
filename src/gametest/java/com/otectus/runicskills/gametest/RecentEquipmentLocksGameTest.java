package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.handler.HandlerSkill;
import com.otectus.runicskills.integration.common.IntegrationModule;
import com.otectus.runicskills.integration.lock.RecentEquipmentLockProvider;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(RunicSkills.MOD_ID)
@PrefixGameTestTemplate(false)
public class RecentEquipmentLocksGameTest {
    @GameTest(template = "empty")
    public static void defaultsGenerateGearLocksForEveryInstalledRecentModule(GameTestHelper helper) {
        var originalLocks = com.otectus.runicskills.handler.HandlerLockItemsConfig.HANDLER.instance().lockItemList;
        var defaults = new HandlerCommonConfig();
        helper.assertTrue(defaults.enableItemLocks && defaults.enableTConstructLockItems
                && defaults.simplySwordsAutomaticEquipmentGates && defaults.simplyMoreAutomaticEquipmentGates
                && defaults.tomAutomaticEquipmentGates && defaults.tideAutomaticEquipmentGates,
                "Fresh defaults must enable all recent equipment progression");
        // On the server thread instance() is the server's own configuration (an authoritative snapshot
        // only stands in for it on a client), so the switches are changed there and restored afterwards.
        var cfg = HandlerCommonConfig.HANDLER.instance();
        boolean locks = cfg.enableItemLocks, swords = cfg.simplySwordsAutomaticEquipmentGates, more = cfg.simplyMoreAutomaticEquipmentGates,
                tom = cfg.tomAutomaticEquipmentGates, tide = cfg.tideAutomaticEquipmentGates;
        try {
            cfg.enableItemLocks = true; cfg.simplySwordsAutomaticEquipmentGates = true; cfg.simplyMoreAutomaticEquipmentGates = true;
            cfg.tomAutomaticEquipmentGates = true; cfg.tideAutomaticEquipmentGates = true;
            for (var module : IntegrationModule.values()) {
                var provider = new RecentEquipmentLockProvider(module);
                var generated = provider.generateLockItems();
                if (!ModList.get().isLoaded(module.modId)) {
                    helper.assertTrue(generated.isEmpty(), "Absent mods must contribute no locks");
                    continue;
                }
                helper.assertTrue(!generated.isEmpty(), module.id + " must gate real registered equipment");
                var merged = HandlerSkill.getSkill();
                for (var item : generated) {
                    helper.assertTrue(merged.containsKey(item.Item), "Provider must contribute to effective lock table: " + item.Item);
                }
                var sample = generated.get(0);
                var stack = new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM
                        .get(net.minecraft.resources.ResourceLocation.parse(sample.Item)));
                var player = MockPlayers.connectedServerPlayer(helper, "lock_" + module.id);
                var skills = com.otectus.runicskills.common.capability.SkillCapability.get(player);
                for (var skill : com.otectus.runicskills.registry.RegistrySkills.getCachedValues()) skills.setSkillLevel(skill, 1);
                helper.assertTrue(!skills.canUseItemSilent(player, stack), "Novice must be refused " + sample.Item);
                for (var skill : com.otectus.runicskills.registry.RegistrySkills.getCachedValues()) skills.setSkillLevel(skill, cfg.skillMaxLevel);
                helper.assertTrue(skills.canUseItemSilent(player, stack), "Meeting requirements must allow " + sample.Item);
                for (var skill : com.otectus.runicskills.registry.RegistrySkills.getCachedValues()) skills.setSkillLevel(skill, 2);
                // A manual entry is the server's configured lock list; the rule table is rebuilt from it.
                // (UpdateLockItems installs the client's synced copy and decides nothing on the server.)
                var lockConfig = com.otectus.runicskills.handler.HandlerLockItemsConfig.HANDLER.instance();
                var configured = lockConfig.lockItemList;
                lockConfig.lockItemList = new java.util.ArrayList<>(configured);
                lockConfig.lockItemList.add(new com.otectus.runicskills.config.models.LockItem(
                        sample.Item, new com.otectus.runicskills.config.models.LockItem.Skill("strength", 2)));
                try {
                    HandlerSkill.getSkill();
                    helper.assertTrue(skills.canUseItemSilent(player, stack), "Manual override must replace generated requirements for "
                            + sample.Item + "; effective entry " + HandlerSkill.getSkill().get(sample.Item));
                } finally {
                    lockConfig.lockItemList = configured;
                    HandlerSkill.getSkill();
                }
                HandlerSkill.getSkill();
                cfg.enableItemLocks = false;
                helper.assertTrue(provider.generateLockItems().isEmpty(), "Master opt-out must stop generation");
                HandlerSkill.getSkill();
                helper.assertTrue(skills.canUseItemSilent(player, stack), "Master opt-out must allow existing generated locks");
                cfg.enableItemLocks = true;
                switch (module) {
                    case SIMPLY_SWORDS -> cfg.simplySwordsAutomaticEquipmentGates = false;
                    case SIMPLY_MORE -> cfg.simplyMoreAutomaticEquipmentGates = false;
                    case TOM -> cfg.tomAutomaticEquipmentGates = false;
                    case TIDE -> cfg.tideAutomaticEquipmentGates = false;
                }
                helper.assertTrue(provider.generateLockItems().isEmpty(), module.id + " opt-out must stop generation");
                HandlerSkill.getSkill();
                helper.assertTrue(skills.canUseItemSilent(player, stack), "Per-mod opt-out must remove effective generated locks");
            }
        } finally {
            cfg.enableItemLocks = locks; cfg.simplySwordsAutomaticEquipmentGates = swords; cfg.simplyMoreAutomaticEquipmentGates = more;
            cfg.tomAutomaticEquipmentGates = tom; cfg.tideAutomaticEquipmentGates = tide;
            HandlerSkill.getSkill();
        }
        helper.succeed();
    }
}
