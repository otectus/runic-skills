package com.otectus.runicskills.integration.common;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.OmittedIntegrations;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What each integration this edition knows about is actually doing on this install, as one
 * machine-readable report ({@code debug/runicskills-integration-status.json}).
 *
 * <p>The rows come from the packaged table generated with {@code compat/neoforge-1.21.1.json}, so the
 * report and the compatibility manifest name the same integrations and the same verified versions.
 * The states are kept apart because each one asks something different of an operator:
 * <ul>
 *   <li>{@link State#SUPPORTED} — installed, enabled, its adapter loaded and every hook it owns
 *       merged. {@code versionVerified} says whether the installed build is the pinned one.</li>
 *   <li>{@link State#ABSENT} — none of its mods is installed.</li>
 *   <li>{@link State#DISABLED} — installed and switched off by its configuration toggle.</li>
 *   <li>{@link State#UNAVAILABLE} — installed, but a native capability it depends on is not
 *       available (four-mod evidence).</li>
 *   <li>{@link State#UNSUPPORTED_VERSION} — installed at a build its hooks were not read against, so
 *       those hooks stood down and only the public-API half runs.</li>
 *   <li>{@link State#FAILED_VERIFICATION} — something that should have happened did not: the adapter
 *       failed to load, or an approved hook did not merge.</li>
 *   <li>{@link State#OMITTED} — this edition omits the integration; reported whether or not a jar
 *       with one of its ids is installed.</li>
 *   <li>{@link State#DISTINGUISHED} — a related project this edition deliberately does not treat as
 *       the target.</li>
 * </ul>
 */
public final class IntegrationStatusReport {
    private IntegrationStatusReport() {}

    public enum State { SUPPORTED, ABSENT, DISABLED, UNAVAILABLE, UNSUPPORTED_VERSION, FAILED_VERIFICATION, OMITTED, DISTINGUISHED }

    /** One row of the packaged table. */
    public record Spec(String id, String name, String status, String kind, List<String> mods,
                       Map<String, String> verifiedVersions, String configToggle, String runtimeProfile) {}

    /** One computed row. */
    public record Entry(Spec spec, State state, Map<String, String> installed, boolean versionVerified,
                        List<String> hooks, List<String> problems, String detail) {}

    private static final String TABLE = "/runicskills/compat/integrations.json";
    private static final Map<String, String> ADAPTER_FAILURES = new ConcurrentHashMap<>();
    private static final Set<String> ADAPTERS_LOADED = ConcurrentHashMap.newKeySet();
    private static volatile List<Entry> last = List.of();

    /** Called by {@code RunicSkills.tryLoadIntegration} when an adapter constructs. */
    public static void adapterLoaded(String modId, String className) {
        ADAPTERS_LOADED.add(modId + " " + className);
    }

    /** Called by {@code RunicSkills.tryLoadIntegration} when an adapter's mod is present but it fails. */
    public static void adapterFailed(String modId, String className, Throwable failure) {
        ADAPTER_FAILURES.put(modId + " " + className, String.valueOf(failure));
    }

    /** The packaged table; empty (and logged) when the resource is missing, which only a broken build does. */
    public static List<Spec> table() {
        try (InputStream in = IntegrationStatusReport.class.getResourceAsStream(TABLE)) {
            if (in == null) {
                RunicSkills.getLOGGER().error("Runic Skills integration table {} is missing from the jar", TABLE);
                return List.of();
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            List<Spec> specs = new ArrayList<>();
            for (JsonElement element : root.getAsJsonArray("integrations")) {
                JsonObject row = element.getAsJsonObject();
                List<String> mods = new ArrayList<>();
                row.getAsJsonArray("mods").forEach(mod -> mods.add(mod.getAsString()));
                Map<String, String> verified = new LinkedHashMap<>();
                row.getAsJsonObject("verifiedVersions").entrySet().forEach(e -> verified.put(e.getKey(), e.getValue().getAsString()));
                specs.add(new Spec(row.get("id").getAsString(), row.get("name").getAsString(), row.get("status").getAsString(),
                        row.get("kind").getAsString(), List.copyOf(mods), Map.copyOf(verified),
                        string(row, "configToggle"), string(row, "runtimeProfile")));
            }
            return List.copyOf(specs);
        } catch (IOException | RuntimeException failure) {
            RunicSkills.getLOGGER().error("Runic Skills integration table {} could not be read", TABLE, failure);
            return List.of();
        }
    }

    private static String string(JsonObject row, String key) {
        JsonElement value = row.get(key);
        return value == null || value.isJsonNull() ? null : value.getAsString();
    }

    /** Computes every row against the running game. Runs the mixin audit first. */
    public static List<Entry> compute() {
        List<MixinAudit.Row> audit = MixinAudit.run();
        List<Entry> entries = new ArrayList<>();
        for (Spec spec : table()) entries.add(compute(spec, audit));
        last = List.copyOf(entries);
        return last;
    }

    public static List<Entry> last() {
        return last;
    }

    private static Entry compute(Spec spec, List<MixinAudit.Row> audit) {
        Map<String, String> installed = new LinkedHashMap<>();
        for (String mod : spec.mods()) {
            ModList.get().getModContainerById(mod).ifPresent(c -> installed.put(mod, c.getModInfo().getVersion().toString()));
        }
        List<String> hooks = new ArrayList<>(), problems = new ArrayList<>();
        if ("omitted".equals(spec.status())) {
            String reason = spec.mods().stream().map(OmittedIntegrations::ownerOfMod).flatMap(java.util.Optional::stream)
                    .map(OmittedIntegrations.Family::reason).findFirst().orElse("omitted from this edition");
            return new Entry(spec, State.OMITTED, installed, false, hooks, problems, reason);
        }
        if ("distinguished".equals(spec.status())) {
            return new Entry(spec, State.DISTINGUISHED, installed, false, hooks, problems,
                    "related project, not an integration target of this edition");
        }
        boolean versionVerified = !installed.isEmpty() && installed.entrySet().stream()
                .allMatch(e -> e.getValue().equals(spec.verifiedVersions().get(e.getKey()))
                        || HookProfiles.isAnyVerifiedVersion(e.getKey(), e.getValue()));
        if (installed.isEmpty()) return new Entry(spec, State.ABSENT, installed, false, hooks, problems, "not installed");
        if (spec.configToggle() != null && !toggle(spec.configToggle())) {
            return new Entry(spec, State.DISABLED, installed, versionVerified, hooks, problems, spec.configToggle() + " = false");
        }
        boolean skippedForVersion = false;
        for (MixinAudit.Row row : audit) {
            String owner = HookProfiles.ownerMod(row.simpleName()).orElse(null);
            if (owner == null || !spec.mods().contains(owner)) continue;
            hooks.add(row.simpleName() + ": " + (row.decision() == null ? "undecided" : row.decision().name().toLowerCase(java.util.Locale.ROOT))
                    + (row.failures().isEmpty() ? "" : " " + row.failures()));
            if (!row.verified()) problems.addAll(row.failures().stream().map(f -> row.simpleName() + " " + f).toList());
            if (row.decision() == HookProfiles.Decision.UNSUPPORTED_VERSION || row.decision() == HookProfiles.Decision.UNVERIFIED_ARTIFACT) {
                skippedForVersion = true;
            }
        }
        ADAPTER_FAILURES.forEach((key, failure) -> {
            if (spec.mods().contains(key.substring(0, key.indexOf(' ')))) problems.add("adapter " + key.substring(key.indexOf(' ') + 1) + " failed: " + failure);
        });
        if (!problems.isEmpty()) return new Entry(spec, State.FAILED_VERIFICATION, installed, versionVerified, hooks, problems, String.join("; ", problems));
        if (skippedForVersion) return new Entry(spec, State.UNSUPPORTED_VERSION, installed, false, hooks, problems,
                "installed build differs from the verified " + spec.verifiedVersions() + "; its version-gated hooks stood down");
        if (spec.mods().contains(com.otectus.runicskills.integration.ParCoolPresence.MOD_ID) && spec.mods().size() == 1) {
            var pcState = com.otectus.runicskills.integration.ParCoolCompatibilityStatus.effectiveState();
            if (pcState == com.otectus.runicskills.integration.ParCoolCompatibilityStatus.State.FAILED) {
                return new Entry(spec, State.FAILED_VERIFICATION, installed, versionVerified, hooks,
                        List.of("ParCool postApply hook verification failed"),
                        com.otectus.runicskills.integration.ParCoolCompatibilityStatus.describe());
            }
            if (pcState == com.otectus.runicskills.integration.ParCoolCompatibilityStatus.State.UNSUPPORTED_VERSION) {
                return new Entry(spec, State.UNSUPPORTED_VERSION, installed, false, hooks, problems,
                        com.otectus.runicskills.integration.ParCoolPresence.verificationDetail());
            }
        }
        if ("epicfight".equals(spec.id())) {
            var efState = com.otectus.runicskills.integration.EpicFightCompatibilityStatus.effectiveState();
            if (efState == com.otectus.runicskills.integration.EpicFightCompatibilityStatus.State.FAILED) {
                return new Entry(spec, State.FAILED_VERIFICATION, installed, versionVerified, hooks,
                        List.of("Epic Fight adapter failed verification"),
                        com.otectus.runicskills.integration.EpicFightCompatibilityStatus.describe());
            }
            if (efState == com.otectus.runicskills.integration.EpicFightCompatibilityStatus.State.UNSUPPORTED_VERSION) {
                return new Entry(spec, State.UNSUPPORTED_VERSION, installed, false, hooks, problems,
                        com.otectus.runicskills.integration.EpicFightPresence.verificationDetail());
            }
        }
        for (IntegrationModule module : IntegrationModule.values()) {
            if (module == IntegrationModule.TOM || !spec.mods().contains(module.modId)) continue;
            var state = IntegrationRuntime.check(module, IntegrationAvailability.Feature.PERKS,
                    IntegrationAvailability.Capability.CLASSIFICATION);
            switch (state.state()) {
                case UNVERIFIED_VERSION, UNVERIFIED_ARTIFACT:
                    return new Entry(spec, State.UNSUPPORTED_VERSION, installed, false, hooks, problems, state.explanation());
                case DISABLED, OBSERVE:
                    return new Entry(spec, State.DISABLED, installed, versionVerified, hooks, problems, state.explanation());
                case UNAVAILABLE:
                    return new Entry(spec, State.UNAVAILABLE, installed, versionVerified, hooks, problems, state.explanation());
                default:
                    break;
            }
        }
        return new Entry(spec, State.SUPPORTED, installed, versionVerified, hooks, problems,
                versionVerified ? "verified build" : "installed build differs from the verified " + spec.verifiedVersions()
                        + "; no version-gated hook depends on it");
    }

    private static boolean toggle(String field) {
        try {
            Object config = HandlerCommonConfig.HANDLER.instance();
            return config.getClass().getField(field).getBoolean(config);
        } catch (ReflectiveOperationException | RuntimeException failure) {
            // A toggle the table names but the config does not have is a build defect; report it on.
            RunicSkills.getLOGGER().warn("Integration toggle {} is not a boolean config field", field);
            return true;
        }
    }

    /** The report as JSON: every integration row and every audited mixin. */
    public static JsonObject toJson(List<Entry> entries) {
        JsonObject root = new JsonObject();
        root.addProperty("schema_version", 1);
        root.addProperty("runic_version", ModList.get().getModContainerById(RunicSkills.MOD_ID)
                .map(c -> c.getModInfo().getVersion().toString()).orElse("unknown"));
        var stackDecision = com.otectus.runicskills.common.inventory.StackRepresentationProvider.decision();
        root.addProperty("stack_representation", stackDecision.provider().name());
        JsonObject stackDetail = new JsonObject();
        stackDetail.addProperty("provider", stackDecision.provider().name());
        stackDetail.addProperty("primary_owner", stackDecision.primaryOwnerModId());
        stackDetail.addProperty("wire_signature", stackDecision.wireSignature());
        stackDetail.addProperty("bound_known", stackDecision.boundKnown());
        stackDetail.addProperty("max_representable_count",
                stackDecision.boundKnown() ? String.valueOf(stackDecision.maxRepresentableCount()) : "unknown");
        stackDetail.addProperty("pack_mule_capacity",
                stackDecision.grantsPackMuleCapacity() ? "available" : "deferred");
        stackDetail.addProperty("reason", stackDecision.reason());
        stackDetail.addProperty("detail", stackDecision.detail());
        JsonObject ownersObj = new JsonObject();
        ownersObj.addProperty("save_counts", stackDecision.owners().saveCounts());
        ownersObj.addProperty("ordinary_packet_counts", stackDecision.owners().ordinaryPacketCounts());
        ownersObj.addProperty("creative_decode_and_placement", stackDecision.owners().creativeDecodeAndPlacement());
        ownersObj.addProperty("player_capacity", stackDecision.owners().playerCapacity());
        ownersObj.addProperty("menus", stackDecision.owners().menus());
        ownersObj.addProperty("wrappers", stackDecision.owners().wrappers());
        stackDetail.add("owners", ownersObj);
        JsonArray participantsArr = new JsonArray();
        for (var p : stackDecision.participants()) {
            JsonObject po = new JsonObject();
            po.addProperty("mod_id", p.modId());
            po.addProperty("version", p.version());
            po.addProperty("sha256", p.sha256());
            po.addProperty("mixin_package", p.mixinPackage());
            participantsArr.add(po);
        }
        stackDetail.add("participants", participantsArr);
        root.add("stack_representation_detail", stackDetail);
        JsonObject parcoolDetail = new JsonObject();
        com.otectus.runicskills.integration.ParCoolCompatibilityStatus.capabilities().forEach(parcoolDetail::addProperty);
        root.add("parcool_detail", parcoolDetail);
        JsonObject epicFightDetail = new JsonObject();
        com.otectus.runicskills.integration.EpicFightCompatibilityStatus.capabilities().forEach(epicFightDetail::addProperty);
        root.add("epicfight_detail", epicFightDetail);
        Map<State, Integer> counts = new EnumMap<>(State.class);
        JsonArray rows = new JsonArray();
        for (Entry entry : entries) {
            counts.merge(entry.state(), 1, Integer::sum);
            JsonObject row = new JsonObject();
            row.addProperty("id", entry.spec().id());
            row.addProperty("name", entry.spec().name());
            row.addProperty("state", entry.state().name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'));
            JsonObject installed = new JsonObject();
            entry.installed().forEach(installed::addProperty);
            row.add("installed", installed);
            JsonObject verified = new JsonObject();
            entry.spec().verifiedVersions().forEach(verified::addProperty);
            row.add("verified", verified);
            row.addProperty("version_verified", entry.versionVerified());
            JsonArray hooks = new JsonArray();
            entry.hooks().forEach(hooks::add);
            row.add("hooks", hooks);
            row.addProperty("detail", entry.detail());
            rows.add(row);
        }
        JsonObject summary = new JsonObject();
        counts.forEach((state, count) -> summary.addProperty(state.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'), count));
        root.add("summary", summary);
        root.add("integrations", rows);
        JsonArray mixins = new JsonArray();
        for (MixinAudit.Row audit : MixinAudit.last()) {
            JsonObject row = new JsonObject();
            row.addProperty("mixin", audit.mixin());
            row.addProperty("decision", audit.decision() == null ? "undecided" : audit.decision().name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'));
            row.addProperty("detail", audit.detail());
            JsonArray targets = new JsonArray();
            audit.targets().stream().sorted().forEach(targets::add);
            row.add("targets", targets);
            JsonArray merged = new JsonArray();
            audit.merged().stream().sorted().forEach(merged::add);
            row.add("merged", merged);
            row.addProperty("verified", audit.verified());
            JsonArray failures = new JsonArray();
            audit.failures().forEach(failures::add);
            row.add("failures", failures);
            mixins.add(row);
        }
        root.add("mixins", mixins);
        return root;
    }

    /** Computes the report and writes it under the server directory. Returns the path, or null on failure. */
    public static Path write(MinecraftServer server) {
        List<Entry> entries = compute();
        JsonObject json = toJson(entries);
        Path path = server.getServerDirectory().resolve("debug/runicskills-integration-status.json").toAbsolutePath();
        try {
            Files.createDirectories(path.getParent());
            Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
            Files.writeString(path, gson.toJson(json) + "\n", StandardCharsets.UTF_8);
        } catch (IOException failure) {
            RunicSkills.getLOGGER().error("Could not write the Runic Skills integration status report to {}", path, failure);
            return null;
        }
        long mixinFailures = MixinAudit.last().stream().filter(row -> !row.verified()).count();
        RunicSkills.getLOGGER().info("Runic Skills integration status {} ; {} mixin(s) audited, {} unverified; report at {}",
                json.getAsJsonObject("summary"), MixinAudit.last().size(), mixinFailures, path);
        for (Entry entry : entries) {
            if (entry.state() == State.FAILED_VERIFICATION || entry.state() == State.UNSUPPORTED_VERSION) {
                RunicSkills.getLOGGER().warn("Runic Skills integration {}: {} ({})", entry.spec().id(), entry.state(), entry.detail());
            }
        }
        return path;
    }
}
