package com.otectus.runicskills.registry.availability;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.registry.availability.FeatureAvailability.Reason;
import net.minecraft.ResourceLocationException;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import org.apache.maven.artifact.versioning.InvalidVersionSpecificationException;
import org.apache.maven.artifact.versioning.VersionRange;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Requirements that datapacks add to features: {@code data/<namespace>/feature_requirements/*.json}.
 *
 * <p>A file holds {@code perks}, {@code passives}, {@code powers} and {@code titles} objects, each mapping a feature
 * id to its requirements. A pack can only add requirements or switch a feature off. It cannot lift a
 * built-in one, because a feature whose integration is missing has nothing to run. Several files may
 * name the same feature; all of them apply. The format is documented in {@code docs/FEATURE_AVAILABILITY.md}.
 */
public final class FeatureRequirements {

    /** The most features datapacks may constrain; more could not be synchronized in one packet. */
    public static final int MAX_FEATURES = 4096;

    private static final Set<String> FIELDS = Set.of("all_of", "any_of", "items", "enabled", "reason");

    /** A mod, optionally in a version range. */
    public record ModRequirement(String modId, @Nullable VersionRange range) {

        @Nullable
        FeatureAvailability problem() {
            ModContainer container = ModList.get().getModContainerById(modId).orElse(null);
            if (container == null) return FeatureAvailability.unavailable(Reason.MISSING_MOD, modId);
            if (range != null && !range.containsVersion(container.getModInfo().getVersion())) {
                return FeatureAvailability.unavailable(Reason.UNSUPPORTED_VERSION, container.getModInfo().getDisplayName());
            }
            return null;
        }
    }

    /**
     * Everything one file asks of one feature.
     *
     * @param allOf   mods that must all be installed
     * @param anyOf   alternatives, of which one is enough
     * @param items   item ids, or tags written with a leading {@code #}; one existing item is enough
     *                for each entry
     * @param enabled {@code false} switches the feature off
     * @param reason  a text or translation key shown instead of the generated reason
     */
    public record Requirement(List<ModRequirement> allOf, List<ModRequirement> anyOf, List<String> items,
                              boolean enabled, @Nullable String reason) {

        @Nullable
        FeatureAvailability problem() {
            FeatureAvailability problem = findProblem();
            return problem == null || reason == null ? problem
                    : FeatureAvailability.unavailable(Reason.DISABLED_BY_DATAPACK, reason);
        }

        @Nullable
        private FeatureAvailability findProblem() {
            if (!enabled) return FeatureAvailability.unavailable(Reason.DISABLED_BY_DATAPACK);
            for (ModRequirement mod : allOf) {
                FeatureAvailability problem = mod.problem();
                if (problem != null) return problem;
            }
            if (!anyOf.isEmpty() && anyOf.stream().allMatch(mod -> mod.problem() != null)) {
                return FeatureAvailability.unavailable(Reason.MISSING_ANY_MOD,
                        anyOf.stream().map(ModRequirement::modId).toArray(String[]::new));
            }
            for (String item : items) {
                if (!exists(item)) return FeatureAvailability.unavailable(Reason.CONTENT_MISSING, item);
            }
            return null;
        }

        private static boolean exists(String item) {
            if (!item.startsWith("#")) return BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(item));
            TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(item.substring(1)));
            return BuiltInRegistries.ITEM.getTag(tag).map(holders -> holders.size() > 0).orElse(false);
        }
    }

    private static volatile Map<Availability.Key, List<Requirement>> requirements = Map.of();
    /** Answers, because a requirement cannot change between reloads. An empty list means "met". */
    private static final Map<Availability.Key, List<FeatureAvailability>> ANSWERS = new ConcurrentHashMap<>();

    private FeatureRequirements() {
    }

    /** The first unmet datapack requirement of a feature, or {@code null}. */
    @Nullable
    static FeatureAvailability problem(FeatureKind kind, ResourceLocation id) {
        if (requirements.isEmpty()) return null;
        List<FeatureAvailability> answer = ANSWERS.computeIfAbsent(new Availability.Key(kind, id), key -> {
            for (Requirement requirement : requirements.getOrDefault(key, List.of())) {
                FeatureAvailability problem = requirement.problem();
                if (problem != null) return List.of(problem);
            }
            return List.of();
        });
        return answer.isEmpty() ? null : answer.get(0);
    }

    public static void replaceAll(Map<Availability.Key, List<Requirement>> next) {
        requirements = Map.copyOf(next);
        ANSWERS.clear();
    }

    /** Forgets the answers. Tags are bound after the files are read, so this follows every reload. */
    public static void invalidate() {
        ANSWERS.clear();
    }

    public static int size() {
        return requirements.size();
    }

    // -- Reading ------------------------------------------------------------------------------------

    /**
     * Reads one file into {@code into}, reporting every mistake it finds instead of stopping at the
     * first. An entry with a mistake is skipped as a whole.
     *
     * @param exists whether a feature is registered, by kind and id
     * @param errors one line per mistake, each naming the entry it is in
     */
    public static void read(JsonElement file, java.util.function.Predicate<Availability.Key> exists,
                            Map<Availability.Key, List<Requirement>> into, List<String> errors) {
        if (!file.isJsonObject()) {
            errors.add("the file must hold a JSON object");
            return;
        }
        JsonObject root = file.getAsJsonObject();
        for (String field : root.keySet()) {
            FeatureKind kind = switch (field) {
                case "perks" -> FeatureKind.PERK;
                case "passives" -> FeatureKind.PASSIVE;
                case "powers" -> FeatureKind.POWER;
                case "titles" -> FeatureKind.TITLE;
                default -> null;
            };
            if (kind == null) {
                if (!field.startsWith("_")) errors.add("unknown field \"" + field + "\"; use perks, passives, powers or titles");
                continue;
            }
            if (!root.get(field).isJsonObject()) {
                errors.add("\"" + field + "\" must be an object of feature ids");
                continue;
            }
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject(field).entrySet()) {
                String where = field + " \"" + entry.getKey() + "\": ";
                try {
                    ResourceLocation id = featureId(entry.getKey());
                    Availability.Key key = new Availability.Key(kind, id);
                    if (!exists.test(key)) throw new JsonParseException("no " + kind.id() + " is registered under " + id);
                    Requirement requirement = requirement(GsonHelper.convertToJsonObject(entry.getValue(), "requirement"));
                    if (into.size() >= MAX_FEATURES && !into.containsKey(key)) {
                        errors.add(where + "ignored, because " + MAX_FEATURES + " features already have requirements");
                        return;
                    }
                    into.computeIfAbsent(key, k -> new ArrayList<>()).add(requirement);
                } catch (JsonParseException | ResourceLocationException e) {
                    errors.add(where + e.getMessage());
                }
            }
        }
    }

    private static ResourceLocation featureId(String text) {
        return text.indexOf(':') < 0 ? ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, text) : ResourceLocation.parse(text);
    }

    private static Requirement requirement(JsonObject json) {
        for (String field : json.keySet()) {
            if (!FIELDS.contains(field) && !field.startsWith("_")) throw new JsonParseException("unknown field \"" + field + "\"");
        }
        List<String> items = new ArrayList<>();
        for (JsonElement item : GsonHelper.getAsJsonArray(json, "items", new JsonArray())) {
            String text = GsonHelper.convertToString(item, "items entry");
            ResourceLocation.parse(text.startsWith("#") ? text.substring(1) : text);
            items.add(text);
        }
        List<ModRequirement> allOf = mods(json, "all_of");
        List<ModRequirement> anyOf = mods(json, "any_of");
        boolean enabled = GsonHelper.getAsBoolean(json, "enabled", true);
        if (allOf.isEmpty() && anyOf.isEmpty() && items.isEmpty() && enabled) {
            throw new JsonParseException("requires nothing; add all_of, any_of or items, or set enabled to false");
        }
        return new Requirement(List.copyOf(allOf), List.copyOf(anyOf), List.copyOf(items), enabled,
                GsonHelper.getAsString(json, "reason", null));
    }

    private static List<ModRequirement> mods(JsonObject json, String field) {
        List<ModRequirement> mods = new ArrayList<>();
        for (JsonElement element : GsonHelper.getAsJsonArray(json, field, new JsonArray())) {
            if (!element.isJsonObject()) {
                mods.add(new ModRequirement(modId(GsonHelper.convertToString(element, field + " entry")), null));
                continue;
            }
            JsonObject mod = element.getAsJsonObject();
            String version = GsonHelper.getAsString(mod, "version", null);
            try {
                mods.add(new ModRequirement(modId(GsonHelper.getAsString(mod, "mod")),
                        version == null ? null : VersionRange.createFromVersionSpec(version)));
            } catch (InvalidVersionSpecificationException e) {
                throw new JsonParseException("\"" + version + "\" is not a version range such as [1.2,) or [1.2,2.0)");
            }
        }
        return mods;
    }

    private static String modId(String text) {
        if (!text.matches("[a-z][a-z0-9_-]{1,63}")) throw new JsonParseException("\"" + text + "\" is not a mod id");
        return text;
    }

    /** A mutable copy for tests that add a requirement and put the old set back. */
    public static Map<Availability.Key, List<Requirement>> snapshot() {
        return new HashMap<>(requirements);
    }
}
