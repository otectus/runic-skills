package com.otectus.runicskills.config.models;

import com.google.gson.annotations.SerializedName;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.util.LogOnce;
import com.otectus.runicskills.config.conditions.ConditionImpl;
import com.otectus.runicskills.config.conditions.IntegerConditionImpl;
import com.otectus.runicskills.handler.HandlerConditions;
import com.otectus.runicskills.registry.title.Title;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Locale;
import java.util.regex.Pattern;
import com.otectus.runicskills.registry.availability.FeatureAvailability;

public class TitleModel {
    // @SerializedName alternates let plain Gson read both the current Pascal-case format AND
    // legacy files written by the old YACL serializer, which named nested-POJO fields in
    // snake_case (title_id, hide_requirements, ...). Without these, every entry in a legacy
    // titles.json5 silently fell back to the no-arg constructor default ("rookie"), collapsing
    // the whole list to a single title. New writes use the primary (Pascal) name.
    @SerializedName(value = "TitleId", alternate = {"title_id"})
    public String TitleId;

    @SerializedName(value = "Conditions", alternate = {"conditions"})
    public List<String> Conditions = new ArrayList<>();

    @SerializedName(value = "Default", alternate = {"default"})
    public boolean Default;

    @SerializedName(value = "HideRequirements", alternate = {"hide_requirements"})
    public Boolean HideRequirements = false;

    private transient Title _title;

    public Title getTitle() {
        return _title;
    }

    /**
     * Re-attaches this model to an already-registered {@link Title}. Needed after
     * {@code /skillsreload}: the reload replaces titleList with fresh Gson-built instances whose
     * transient {@code _title} is null, while the Forge title registry (frozen at startup) still
     * holds the original Title objects.
     */
    public void bind(Title title) {
        _title = title;
        title.define(this);
    }

    public TitleModel() {
        TitleId = "rookie";
        Conditions = new ArrayList<>();
        Default = true;
        HideRequirements = false;
    }

    public TitleModel(String titleID, List<String> conditions, boolean isDefault) {
        TitleId = titleID;
        Conditions = conditions;
        Default = isDefault;
        HideRequirements = false;
    }

    public TitleModel(String titleID, List<String> conditions, boolean isDefault, boolean hideRequirements) {
        TitleId = titleID;
        Conditions = conditions;
        Default = isDefault;
        HideRequirements = hideRequirements;
    }

    @Override
    public String toString() {
        return String.format("%s:%s:%s", TitleId, Conditions == null ? "null" : String.join("=", Conditions), Default);
    }

    /**
     * The string-independent parts of one condition entry: {@code type/variable/comparator/expected}.
     * Pure (no Minecraft/registry types) so parsing is headless-testable; returns {@code null} for
     * a malformed entry. The condition-type lookup happens separately in {@link #parsedConditions()}.
     */
    public record ParsedParts(String type, String variable, EComparator comparator, String expected) {

        // Resource-location paths may contain '/'. Split at the named comparator rather
        // than treating every slash as a delimiter (e.g. minecraft:story/mine_stone).
        private static final Pattern FORMAT = Pattern.compile(
                "^([^/]+)/(.+)/(EQUALS|GREATER|LESS|GREATER_OR_EQUAL|LESS_OR_EQUAL)/(.+)$",
                Pattern.CASE_INSENSITIVE);

        @org.jetbrains.annotations.Nullable
        public static ParsedParts parse(String condition) {
            if (condition == null) return null;
            var match = FORMAT.matcher(condition);
            if (!match.matches() || match.group(1).isBlank() || match.group(2).isBlank()
                    || match.group(4).isBlank()) return null;
            return new ParsedParts(match.group(1), match.group(2),
                    EComparator.valueOf(match.group(3).toUpperCase(Locale.ROOT)), match.group(4));
        }
    }

    /** A fully resolved condition; {@code null} entries mark malformed/unknown conditions (logged once). */
    private record Parsed(ConditionImpl<?> impl, ParsedParts parts) {}

    /** Whether {@code value} parses as a whole number, used to validate integer conditions at load. */
    private static boolean isInteger(String value) {
        if (value == null || value.isEmpty()) return false;
        try {
            Integer.parseInt(value.trim());
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private transient List<Parsed> _parsedConditions;

    /**
     * Parses and resolves {@link #Conditions} once per config load instead of re-splitting every
     * string and re-resolving every comparator/condition type on each periodic title scan (every
     * 200 ticks per player, across ~90 titles). Config reloads replace TitleModel instances, so
     * the cache invalidates naturally. Malformed entries are logged once here, kept as {@code null},
     * and permanently fail the title — same outcome as the previous per-scan skip.
     */
    private List<Parsed> parsedConditions() {
        if (_parsedConditions == null) {
            if (Conditions == null) {
                RunicSkills.getLOGGER().error("Title {} has a null condition list; it cannot be earned.", TitleId);
                _parsedConditions = java.util.Collections.singletonList(null);
                return _parsedConditions;
            }
            List<Parsed> parsed = new ArrayList<>(Conditions.size());
            for (String condition : Conditions) {
                ParsedParts parts = ParsedParts.parse(condition);
                if (parts == null) {
                    RunicSkills.getLOGGER().error(">> Error! Title {} has a wrong formatted condition '{}'. (General/Comparator)", TitleId, condition);
                    parsed.add(null);
                    continue;
                }
                Optional<ConditionImpl<?>> conditionImpl = HandlerConditions.getConditionByName(parts.type());
                if (conditionImpl.isEmpty()) {
                    RunicSkills.getLOGGER().error(">> Error! Title {} has a wrong formatted condition '{}'. (Condition type)", TitleId, condition);
                    parsed.add(null);
                    continue;
                }
                // Reject a non-numeric expected value here, once, naming the title — rather than
                // letting Integer.parseInt throw on every title scan for every player (RS-017).
                if (conditionImpl.get() instanceof IntegerConditionImpl && !isInteger(parts.expected())) {
                    RunicSkills.getLOGGER().error(">> Error! Title {} condition '{}' expects a whole number but found '{}'.",
                            TitleId, condition, parts.expected());
                    parsed.add(null);
                    continue;
                }
                parsed.add(new Parsed(conditionImpl.get(), parts));
            }
            _parsedConditions = parsed;
        }
        return _parsedConditions;
    }

    /**
     * Why nobody can earn this title on this server, or {@code null}. A title that is given to
     * everyone needs nothing. A malformed condition is not reported here; it is logged when parsed.
     */
    @org.jetbrains.annotations.Nullable
    public FeatureAvailability problem() {
        if (Default) return null;
        for (Parsed condition : parsedConditions()) {
            if (condition == null) continue;
            FeatureAvailability problem = condition.impl().problem(condition.parts().variable(), condition.parts().expected());
            if (problem != null) return problem;
        }
        return null;
    }

    public boolean CheckRequirements(ServerPlayer serverPlayer) {

        // If the title should be given by default then lets ignore conditions.
        if (Default) return true;

        int passedConditions = 0;
        for (Parsed condition : parsedConditions()) {
            if (condition == null) continue; // malformed — logged once at parse, can never pass

            // MeetCondition is inside the guard because it is the throwing half. Integer-typed
            // conditions do a bare Integer.parseInt on the expected value, which the parser never
            // validates as numeric, so a title written as `skill/Strength/greater_or_equal/thirty`
            // threw NumberFormatException out of the title scan. That scan runs from
            // EntityJoinLevelEvent and again every 200 ticks per player, so a single typo in
            // titles.json5 disconnected every joining player and then crashed the server tick
            // repeatedly (RS-017). A throw now means "this condition is not met".
            try {
                condition.impl().ProcessVariable(condition.parts().variable(), serverPlayer);
                if (condition.impl().MeetCondition(condition.parts().expected(), condition.parts().comparator())) {
                    passedConditions++;
                }
            } catch (Exception e) {
                // Once per condition: this scan repeats every 200 ticks for every player.
                LogOnce.errorOnce("title-evaluate:" + TitleId + ":" + condition.parts().variable()
                                + ":" + condition.parts().expected(),
                        ">> Error! Title {} failed to evaluate condition '{}/{}': {}",
                        TitleId, condition.parts().variable(), condition.parts().expected(), e.getMessage());
            }
        }

        return passedConditions == parsedConditions().size();
    }

    public DeferredHolder<Title, Title> registry(DeferredRegister<Title> TITLES) {
        bind(register(TitleId, Default));
        return TITLES.register(TitleId, () -> _title);
    }

    private Title register(String name, boolean requirement) {
        ResourceLocation key = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, name);
        return new Title(key, requirement, Boolean.TRUE.equals(this.HideRequirements));
    }

    private boolean Compare(int a, int b, EComparator comparator) {
        return switch (comparator) {
            case EQUALS -> a == b;
            case GREATER -> a > b;
            case LESS -> a < b;
            case GREATER_OR_EQUAL -> a >= b;
            case LESS_OR_EQUAL -> a <= b;
            default -> false;
        };
    }

    public enum EConditionType {

        Skill,
        Stat,
        EntityKilled,
        Special
    }

    public enum EComparator {
        EQUALS,
        GREATER,
        LESS,
        GREATER_OR_EQUAL,
        LESS_OR_EQUAL
    }

}
