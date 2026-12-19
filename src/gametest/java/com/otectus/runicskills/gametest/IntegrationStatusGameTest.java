package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.common.HookProfiles;
import com.otectus.runicskills.integration.common.IntegrationModule;
import com.otectus.runicskills.integration.common.IntegrationRuntime;
import com.otectus.runicskills.integration.common.IntegrationStatusReport;
import com.otectus.runicskills.integration.common.MixinAudit;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The run's own integrations are what it claims to test.
 *
 * <p>Every GameTest that depends on an optional mod skips when the mod is absent, so a profile whose
 * mod failed to load, or whose hooks stood down, would otherwise pass while proving nothing. This
 * test is the guard: it fails when
 * <ul>
 *   <li>a mixin the plugin approved did not merge into a target it was approved for;</li>
 *   <li>a mod is installed at the exact build a hook profile was read against and that profile's
 *       mixins were not all approved;</li>
 *   <li>an integration is installed at its verified build, enabled, and not reported
 *       {@code SUPPORTED};</li>
 *   <li>a runtime profile the build requested ({@code -Drunicskills.expectedProfiles}) did not
 *       bring its mods.</li>
 * </ul>
 */
@GameTestHolder(RunicSkills.MOD_ID)
@PrefixGameTestTemplate(false)
public class IntegrationStatusGameTest {

    /** Simple names of the mixins in the config's client list. */
    private static Set<String> clientMixins() {
        try (var in = IntegrationStatusGameTest.class.getResourceAsStream("/runicskills.mixins.json")) {
            if (in == null) throw new GameTestAssertException("runicskills.mixins.json is missing from the jar");
            var root = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            Set<String> names = new java.util.HashSet<>();
            root.getAsJsonArray("client").forEach(e -> names.add(e.getAsString().substring(e.getAsString().lastIndexOf('.') + 1)));
            return names;
        } catch (java.io.IOException e) {
            throw new GameTestAssertException("runicskills.mixins.json could not be read: " + e);
        }
    }

    @GameTest(template = "empty")
    public static void theRunsIntegrationsAreLoadedMergedAndSupported(GameTestHelper helper) {
        List<IntegrationStatusReport.Entry> entries = IntegrationStatusReport.compute();
        if (entries.isEmpty()) throw new GameTestAssertException("the packaged integration table is empty or missing");
        List<String> problems = new ArrayList<>();

        for (MixinAudit.Row row : MixinAudit.last()) {
            if (!row.verified()) problems.add(row.simpleName() + " was approved but " + row.failures());
        }
        Set<String> clientOnly = clientMixins();
        boolean dedicated = net.neoforged.fml.loading.FMLEnvironment.dist.isDedicatedServer();
        for (HookProfiles.Profile profile : HookProfiles.ALL) {
            String installed = HookProfiles.installedVersion(profile.modId());
            if (!profile.version().equals(installed)) continue;
            for (String mixin : profile.mixins()) {
                // A client mixin is never prepared on a dedicated server, so there is nothing to decide.
                if (dedicated && clientOnly.contains(mixin)) continue;
                var decision = HookProfiles.decision(mixin).orElse(null);
                boolean codexOff = mixin.equals("MixSpellDispenserCastHelper")
                        && !HandlerCommonConfig.HANDLER.instance().enableApprenticeCodexIntegration;
                if (decision != HookProfiles.Decision.APPLIED && !codexOff) {
                    problems.add(mixin + " stood down (" + decision + ") although " + profile.modId() + " " + installed + " is its verified build");
                }
            }
        }
        for (IntegrationModule module : IntegrationModule.values()) {
            if (module == IntegrationModule.TOM) continue;
            var evidence = IntegrationRuntime.localEvidence().get(module);
            if (evidence == null || !module.version.equals(evidence.version()) || !module.sha256.equals(evidence.sha256())) continue;
            List<String> mixins = switch (module) {
                case SIMPLY_SWORDS -> HookProfiles.SIMPLY_SWORDS_MIXINS;
                case SIMPLY_MORE -> HookProfiles.SIMPLY_MORE_MIXINS;
                case TIDE -> HookProfiles.TIDE_MIXINS;
                default -> List.of();
            };
            for (String mixin : mixins) {
                if (HookProfiles.decision(mixin).orElse(null) != HookProfiles.Decision.APPLIED) {
                    problems.add(mixin + " stood down although " + module.modId + " is the verified artifact");
                }
            }
        }
        for (IntegrationStatusReport.Entry entry : entries) {
            if (!"supported".equals(entry.spec().status()) || entry.installed().isEmpty() || !entry.versionVerified()) continue;
            if (entry.state() == IntegrationStatusReport.State.DISABLED) continue;
            if (entry.state() != IntegrationStatusReport.State.SUPPORTED) {
                problems.add(entry.spec().id() + " is installed at its verified build but reports " + entry.state() + ": " + entry.detail());
            }
        }

        String expected = System.getProperty("runicskills.expectedProfiles", "");
        Set<String> profiles = Arrays.stream(expected.split(",")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
        for (IntegrationStatusReport.Spec spec : IntegrationStatusReport.table()) {
            if (spec.runtimeProfile() == null || !profiles.contains(spec.runtimeProfile())) continue;
            for (String mod : spec.mods()) {
                if (!ModList.get().isLoaded(mod)) problems.add("profile " + spec.runtimeProfile() + " was requested but " + mod + " is not loaded");
            }
        }
        if (!problems.isEmpty()) throw new GameTestAssertException(String.join("; ", problems));
        RunicSkills.getLOGGER().info("INTEGRATION_STATUS profiles={} mixins={} supported={}", profiles, MixinAudit.last().size(),
                entries.stream().filter(e -> e.state() == IntegrationStatusReport.State.SUPPORTED).map(e -> e.spec().id()).toList());
        helper.succeed();
    }
}
