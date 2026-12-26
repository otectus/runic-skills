package com.otectus.runicskills.registry.availability;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.otectus.runicskills.integration.common.IntegrationModule;
import com.otectus.runicskills.registry.availability.FeatureRule.Probe;
import com.otectus.runicskills.support.ProjectRoot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Writes the generated half of {@code docs/FEATURE_AVAILABILITY.md} from {@link FeatureManifest} and
 * the English texts, so the matrix cannot say something the code does not do.
 */
final class FeatureMatrixDocument {

    static final Path FILE = ProjectRoot.path("docs/FEATURE_AVAILABILITY.md");
    static final String BEGIN = "<!-- FEATURE-MATRIX:BEGIN (generated from FeatureManifest; run the unit tests with -PupdateFeatureMatrix=true) -->";
    static final String END = "<!-- FEATURE-MATRIX:END -->";

    private static final Path LANG = ProjectRoot.path("src/main/resources/assets/runicskills/lang/en_us.json");
    private static final Path COMPATIBILITY = ProjectRoot.path("compat/neoforge-1.21.1.json");
    private static final Path TITLES = ProjectRoot.path("src/main/java/com/otectus/runicskills/handler/HandlerTitlesConfig.java");
    private static final Pattern TITLE = Pattern.compile("new TitleModel\\(\"([a-z0-9_]+)\",\\s*List\\.of\\(([^)]*)\\)");
    private static final Pattern MOD_CONTENT = Pattern.compile("/([a-z0-9_]+:[a-z0-9_/]+?)/(?:equals|greater|less)");
    private static final Pattern FORMAT = Pattern.compile("%(?:\\d+\\$)?s");

    private final JsonObject lang;
    private final Map<String, String> ranges = new LinkedHashMap<>();
    private final StringBuilder out = new StringBuilder();

    private FeatureMatrixDocument() throws IOException {
        lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        JsonObject declared = JsonParser.parseString(Files.readString(COMPATIBILITY)).getAsJsonObject()
                .getAsJsonObject("declaredOptionalDependencies");
        declared.entrySet().forEach(entry -> ranges.put(entry.getKey(), entry.getValue().getAsString()));
    }

    static String generate() throws IOException {
        return new FeatureMatrixDocument().write();
    }

    private String write() throws IOException {
        integrations();
        for (FeatureKind kind : List.of(FeatureKind.PERK, FeatureKind.PASSIVE, FeatureKind.POWER)) features(kind);
        titles();
        return out.toString();
    }

    // -- Integrations -----------------------------------------------------------------------------

    private void integrations() {
        out.append("## Integrations\n\n")
                .append("| Integration | Mod id | Supported versions | Server switch | Features that need it |\n")
                .append("| :--- | :--- | :--- | :--- | ---: |\n");
        for (Integration integration : Integration.values()) {
            long features = FeatureManifest.all().stream()
                    .filter(rule -> rule.allOf().contains(integration) || rule.anyOf().contains(integration)).count();
            out.append("| ").append(integration.displayName())
                    .append(" | ").append(integration.modIds().isEmpty() ? "`culinaryNamespaces` config list"
                            : integration.modIds().stream().map(id -> "`" + id + "`").collect(Collectors.joining(", ")))
                    .append(" | ").append(versions(integration))
                    .append(" | ").append(integration.switchKey() == null ? "none" : "`" + integration.switchKey() + "`")
                    .append(" | ").append(features).append(" |\n");
        }
        out.append('\n');
    }

    private String versions(Integration integration) {
        if (integration.omittedHere()) return "not part of the NeoForge 1.21.1 edition";
        return switch (integration) {
            case PARCOOL -> "3.4.3.3 or 4.0.2.0, checked by class signature";
            case EPIC_FIGHT -> "21.14.0 or later, checked by class signature";
            case SIMPLY_SWORDS -> exact(IntegrationModule.SIMPLY_SWORDS);
            case SIMPLY_MORE -> exact(IntegrationModule.SIMPLY_MORE);
            case TIDE -> exact(IntegrationModule.TIDE);
            default -> {
                String range = integration.modIds().isEmpty() ? null : ranges.get(integration.modIds().get(0));
                yield range == null ? "any" : "`" + range + "`, enforced by the loader";
            }
        };
    }

    private static String exact(IntegrationModule module) {
        return module.version + " only, checked by file hash";
    }

    // -- Features ---------------------------------------------------------------------------------

    /** Features that share everything but their own description share one table. */
    private record Group(List<Integration> allOf, List<Integration> anyOf, Probe probe, String capability,
                         boolean fallback, String note) {
        static Group of(FeatureRule rule) {
            return new Group(rule.allOf(), rule.anyOf(), rule.probe(), rule.capability(), rule.fallback(), rule.note());
        }
    }

    private void features(FeatureKind kind) throws IOException {
        String title = switch (kind) {
            case PERK -> "Perks";
            case PASSIVE -> "Passives";
            case POWER -> "Powers";
            case TITLE -> "Titles";
        };
        Map<Group, List<FeatureRule>> groups = new LinkedHashMap<>();
        for (FeatureRule rule : FeatureManifest.rules(kind)) {
            groups.computeIfAbsent(Group.of(rule), g -> new ArrayList<>()).add(rule);
        }
        Set<String> plain = new LinkedHashSet<>(FeatureIds.registered(kind));
        FeatureManifest.rules(kind).forEach(rule -> plain.remove(rule.id()));
        Set<String> inert = kind == FeatureKind.POWER ? FeatureIds.inertPowers() : Set.of();
        plain.removeAll(inert);

        out.append("## ").append(title).append("\n\n");
        // Groups that need the same mods for different reasons share one heading.
        groups.keySet().stream().collect(Collectors.groupingBy(FeatureMatrixDocument::heading, LinkedHashMap::new, Collectors.toList()))
                .forEach((heading, sharing) -> {
                    out.append("### ").append(heading).append("\n\n");
                    sharing.forEach(group -> group(kind, group, groups.get(group)));
                });

        out.append("### No dependency\n\nThese ").append(plain.size()).append(' ').append(title.toLowerCase(java.util.Locale.ROOT))
                .append(" use vanilla and Runic Skills mechanics only and are never affected by the mod list:\n\n");
        out.append(plain.stream().map(id -> name(kind, id)).collect(Collectors.joining(", "))).append(".\n\n");
        if (!inert.isEmpty()) {
            out.append("### Registered for old saves only\n\nNot implemented, hidden and never equippable: ")
                    .append(inert.stream().map(id -> name(kind, id)).collect(Collectors.joining(", "))).append(".\n\n");
        }
    }

    /** Titles have no rules of their own: each one needs what its conditions name. */
    private void titles() throws IOException {
        Matcher matcher = TITLE.matcher(Files.readString(TITLES));
        Map<String, String> needs = new LinkedHashMap<>();
        while (matcher.find()) {
            Matcher content = MOD_CONTENT.matcher(matcher.group(2));
            while (content.find()) if (!content.group(1).startsWith("minecraft:")) needs.merge(matcher.group(1), "`" + content.group(1) + "`", (a, b) -> a + ", " + b);
        }
        out.append("## Titles\n\nA title needs the entities, items, blocks, statistics, advancements and dimensions its conditions name. ")
                .append("While one of them does not exist, the title is hidden and cannot be earned. A title that was already earned is kept. ")
                .append("These ").append(needs.size()).append(" built-in titles name content from other mods; all others need nothing:\n\n")
                .append("| Title | Id | Needs |\n| :--- | :--- | :--- |\n");
        needs.forEach((id, content) -> out.append("| ").append(name(FeatureKind.TITLE, id)).append(" | `").append(id)
                .append("` | ").append(content).append(" |\n"));
        out.append('\n');
    }

    private void group(FeatureKind kind, Group group, List<FeatureRule> rules) {
        out.append("- **Requires:** ").append(requires(kind, group)).append('\n');
        out.append("- **Otherwise:** ").append(otherwise(group)).append('\n');
        out.append("- **Why:** ").append(group.note()).append("\n\n");
        out.append(group.fallback() ? "| Feature | Id | With the integration | Without it |\n| :--- | :--- | :--- | :--- |\n"
                : "| Feature | Id | Effect |\n| :--- | :--- | :--- |\n");
        for (FeatureRule rule : rules) {
            out.append("| ").append(name(kind, rule.id())).append(" | `").append(rule.id()).append("` | ")
                    .append(description(kind, rule.id(), "")).append(" |");
            if (group.fallback()) out.append(' ').append(description(kind, rule.id(), ".fallback")).append(" |");
            out.append('\n');
        }
        out.append('\n');
    }

    private static String names(List<Integration> integrations, String joiner) {
        return integrations.stream().map(Integration::displayName).collect(Collectors.joining(joiner));
    }

    private static String heading(Group group) {
        String mods = !group.allOf().isEmpty() ? names(group.allOf(), " + ")
                : !group.anyOf().isEmpty() ? names(group.anyOf(), " or ") : null;
        if (mods != null) return mods + (group.fallback() ? ", with a standalone behaviour" : "");
        return group.probe() == Probe.NONE ? "Always available, formerly tied to a mod" : "Depends on content or settings";
    }

    private static String requires(FeatureKind kind, Group group) {
        List<String> parts = new ArrayList<>();
        if (!group.allOf().isEmpty()) parts.add(names(group.allOf(), " and "));
        if (!group.anyOf().isEmpty()) parts.add("any one of " + names(group.anyOf(), ", "));
        String power = kind == FeatureKind.POWER ? "Powers" : "Perks";
        switch (group.probe()) {
            case TCONSTRUCT -> parts.add("`enableTConstruct" + power + "`, and the verified Tinkers' hooks "
                    + java.util.Arrays.stream(group.capability().split(",")).map(c -> "`" + c + "`").collect(Collectors.joining(", ")));
            case IMMERSIVE -> parts.add("`enableImmersive" + power + "`");
            case EVIDENCE -> parts.add("the exact supported build, the hook each feature uses, and a value above 0 in the config");
            case PARCOOL_ACTION -> parts.add(kind == FeatureKind.PASSIVE ? "ParCool 4"
                    : "`enableParCoolActionGating`, and a ParCool version that has the action");
            case PARCOOL_STAMINA -> parts.add("ParCool's own stamina in use");
            case ITEM_PREFIX -> parts.add("at least one registered `" + group.capability() + "*` item");
            case RUNIC_ITEMS -> parts.add("at least one installed item that counts as runic");
            case STACK_OWNERSHIP -> parts.add("`enablePackMule`, and no other mod that owns stack sizes");
            case ENCHANTMENT_HIDING -> parts.add("`enableScholarEnchantmentHiding`");
            case NONE -> {
            }
        }
        return parts.isEmpty() ? "nothing" : String.join("; ", parts);
    }

    /** Whether every way to satisfy the group leads through an integration this edition omits. */
    private static boolean omitted(Group group) {
        return group.allOf().stream().anyMatch(Integration::omittedHere)
                || !group.anyOf().isEmpty() && group.anyOf().stream().allMatch(Integration::omittedHere);
    }

    private static String otherwise(Group group) {
        if (omitted(group)) return "not in the NeoForge 1.21.1 edition, so always unavailable and hidden here; a rank or "
                + "slot carried over from Forge is kept and suspended.";
        if (group.fallback()) return "switches to the standalone behaviour in the last column. The two never run together.";
        if (group.allOf().isEmpty() && group.anyOf().isEmpty() && group.probe() == Probe.NONE) return "not applicable.";
        return group.probe() == Probe.STACK_OWNERSHIP || group.probe() == Probe.PARCOOL_STAMINA
                ? "unavailable. If another mod owns the mechanic it stays visible with that reason; otherwise it is hidden."
                : "unavailable and hidden; a rank or slot a player already had is kept and suspended.";
    }

    private String name(FeatureKind kind, String id) {
        return text(kind, id, "");
    }

    private String description(FeatureKind kind, String id, String suffix) {
        return kind == FeatureKind.PASSIVE ? "Raises the attribute of the same name." : text(kind, id, ".description" + suffix);
    }

    private String text(FeatureKind kind, String id, String suffix) {
        String key = kind.id() + ".runicskills." + id + suffix;
        if (!lang.has(key)) throw new IllegalStateException("en_us.json has no " + key);
        return FORMAT.matcher(lang.get(key).getAsString()).replaceAll("X").replace("%%", "%").replace("|", "\\|")
                .replace("\n", " ").replaceAll("§.", "");
    }
}
