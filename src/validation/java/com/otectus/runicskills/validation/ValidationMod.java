package com.otectus.runicskills.validation;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Only packaged by productionValidationJar, never in either release artifact. */
@net.neoforged.fml.common.Mod("runicskills_validation")
public final class ValidationMod {
    private java.util.Collection<net.minecraft.gametest.framework.GameTestInfo> tests = java.util.List.of();
    private boolean reported;
    /** NeoForge ticks the GameTest ticker only in development; in production this mod does it. */
    private boolean driveTicker;

    public ValidationMod() {
        // NeoForge 21.1 never enables its GameTest hooks in production (GameTestHooks.isGametestEnabled
        // requires a development launch), so in a production install this separate opt-in mod chooses
        // the tests, starts them against the release jar with vanilla's GameTestRunner, and ticks
        // GameTestTicker.SINGLETON itself.
        if (Boolean.getBoolean("runicskills.productionValidation") || Boolean.getBoolean("runicskills.baselineLocks")) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(this::started);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(this::tick);
        }
    }

    @SuppressWarnings("deprecation")
    private void started(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        if (Boolean.getBoolean("runicskills.baselineLocks")) { BaselineLocksCheck.run(event.getServer()); return; }
        if (Boolean.getBoolean("runicskills.latestPackValidation")) {
            LatestPackChecks.run(event.getServer());
            return;
        }
        try {
            var mod=net.neoforged.fml.ModList.get().getModContainerById("runicskills").orElseThrow();
            com.otectus.runicskills.RunicSkills.getLOGGER().info("FOUR_MOD_PRODUCTION artifact {}",
                    com.otectus.runicskills.integration.common.IntegrationRuntime.sha256(mod.getModInfo().getOwningFile().getFile().getFilePath()));
            com.otectus.runicskills.integration.common.IntegrationRuntime.localEvidence().forEach((module, evidence) ->
                    com.otectus.runicskills.RunicSkills.getLOGGER().info("FOUR_MOD_DEPENDENCY {} {} {}",
                            module.modId, evidence.version(), evidence.sha256()));
            boolean progression = Boolean.getBoolean("runicskills.progressionValidation");
            if (progression) {
                com.otectus.runicskills.integration.lock.LockAudit.write(event.getServer());
                HistoricalProviderCheck.run(event.getServer());
                net.minecraft.gametest.framework.GameTestRegistry.register(Class.forName("com.otectus.runicskills.gametest.PackMuleGameTest"));
                net.minecraft.gametest.framework.GameTestRegistry.register(Class.forName("com.otectus.runicskills.gametest.IncomingEffects220GameTest"));
                net.minecraft.gametest.framework.GameTestRegistry.register(Class.forName("com.otectus.runicskills.gametest.ResolvedLocks220GameTest"));
                net.minecraft.gametest.framework.GameTestRegistry.register(Class.forName("com.otectus.runicskills.gametest.Progression220GameTest"));
            } else {
            net.minecraft.gametest.framework.GameTestRegistry.register(
                    Class.forName("com.otectus.runicskills.gametest.FourModIntegrationGameTest"));
            net.minecraft.gametest.framework.GameTestRegistry.register(
                    Class.forName("com.otectus.runicskills.gametest.RecentEquipmentLocksGameTest"));
            net.minecraft.gametest.framework.GameTestRegistry.register(
                    Class.forName("com.otectus.runicskills.gametest.TideCatchGameTest"));
            net.minecraft.gametest.framework.GameTestRegistry.register(
                    Class.forName("com.otectus.runicskills.gametest.GuardGameTest"));
            net.minecraft.gametest.framework.GameTestRegistry.register(
                    Class.forName("com.otectus.runicskills.gametest.SwordsInspectionGameTest"));
            net.minecraft.gametest.framework.GameTestRegistry.register(Class.forName("com.otectus.runicskills.gametest.SwordsWearGameTest"));
            net.minecraft.gametest.framework.GameTestRegistry.register(Class.forName("com.otectus.runicskills.gametest.WeaponCombatGameTest"));
            }
            driveTicker = !net.neoforged.neoforge.gametest.GameTestHooks.isGametestEnabled();
            var level = event.getServer().overworld();
            var batches = net.minecraft.gametest.framework.GameTestBatchFactory.fromTestFunction(
                    net.minecraft.gametest.framework.GameTestRegistry.getAllTestFunctions(), level);
            var runner = net.minecraft.gametest.framework.GameTestRunner.Builder.fromBatches(batches, level)
                    .newStructureSpawner(new net.minecraft.gametest.framework.StructureGridSpawner(
                            new net.minecraft.core.BlockPos(0, 160, 0), 4, false))
                    .build();
            tests = runner.getTestInfos();
            runner.start();
            if (tests.isEmpty()) throw new IllegalStateException("No production validation tests were registered");
            com.otectus.runicskills.RunicSkills.getLOGGER().info("FOUR_MOD_PRODUCTION running {} tests", tests.size());
        } catch (ReflectiveOperationException | java.io.IOException e) {
            throw new IllegalStateException("Production validation class missing", e);
        }
    }

    private void tick(ServerTickEvent.Post event) {
        if (tests.isEmpty() || reported) return;
        if (driveTicker) net.minecraft.gametest.framework.GameTestTicker.SINGLETON.tick();
        if (tests.stream().allMatch(net.minecraft.gametest.framework.GameTestInfo::isDone)) {
            reported = true;
            var logger = com.otectus.runicskills.RunicSkills.getLOGGER();
            for (var test : tests) {
                if (test.hasFailed()) logger.error("FOUR_MOD_PRODUCTION FAIL {}", test.getTestName(), test.getError());
                else logger.info("FOUR_MOD_PRODUCTION PASS {}", test.getTestName());
            }
        }
    }
}
