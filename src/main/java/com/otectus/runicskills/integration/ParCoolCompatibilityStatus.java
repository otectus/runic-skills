package com.otectus.runicskills.integration;

import com.otectus.runicskills.handler.HandlerCommonConfig;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Runtime compatibility status for the ParCool 4.x Skill Tree integration.
 */
public final class ParCoolCompatibilityStatus {

    public enum State {
        ABSENT,
        UNSUPPORTED_VERSION,
        ACTIVE,
        DISABLED_BY_CONFIG,
        FAILED
    }

    /** Status note while the integration owns ParCool's Skill Tree with action gating on. */
    public static final String ACTIVE_NOTE = "Skill Tree transferred to Runic Skills (22 action perks, 3 passives)";

    private static volatile State state = State.ABSENT;
    private static volatile String note = "";
    private static final Map<String, String> MIXIN_DECISIONS =
            Collections.synchronizedMap(new LinkedHashMap<>());

    private ParCoolCompatibilityStatus() {
    }

    public static void recordMixinDecision(String simpleName, String verdict) {
        if (simpleName != null && verdict != null) {
            MIXIN_DECISIONS.put(simpleName, verdict);
        }
    }

    public static void publish(State newState, String newNote) {
        state = newState != null ? newState : State.ABSENT;
        note = newNote == null ? "" : newNote;
    }

    public static State state() {
        return state;
    }

    public static Map<String, String> mixinDecisions() {
        return Map.copyOf(MIXIN_DECISIONS);
    }

    public static String describe() {
        String version = ParCoolPresence.detectedVersion();
        State current = state;
        String currentNote = note;
        if (current == State.ABSENT && ParCoolPresence.isModLoaded()) {
            current = ParCoolPresence.isSkillTreeSupported() ? State.FAILED : State.UNSUPPORTED_VERSION;
        }
        // The bootstrap publishes once, at mod construction, but every switch it reports on is read
        // live and changes on /skillsreload; report the switches in force now, not at startup.
        if (current == State.ACTIVE || current == State.DISABLED_BY_CONFIG) {
            HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
            if (!cfg.enableParCoolIntegration) {
                current = State.DISABLED_BY_CONFIG;
                currentNote = "enableParCoolIntegration is false";
            } else {
                current = State.ACTIVE;
                currentNote = cfg.enableParCoolActionGating
                        ? ACTIVE_NOTE
                        : "Skill Tree disabled; enableParCoolActionGating is false, so learnable actions are ungated";
            }
        }
        StringBuilder out = new StringBuilder("parcool: ").append(current.name().toLowerCase());
        if (!"absent".equals(version)) {
            out.append(" (").append(version).append(')');
        }
        if (!currentNote.isEmpty()) {
            out.append("; ").append(currentNote);
        }
        if (!MIXIN_DECISIONS.isEmpty()) {
            long applied = MIXIN_DECISIONS.values().stream().filter("applied"::equals).count();
            out.append("; mixins ").append(applied).append('/').append(MIXIN_DECISIONS.size());
            String skipped = MIXIN_DECISIONS.entrySet().stream()
                    .filter(e -> !"applied".equals(e.getValue()))
                    .map(e -> e.getKey() + "=" + e.getValue())
                    .collect(Collectors.joining(", "));
            if (!skipped.isEmpty()) {
                out.append(" [").append(skipped).append(']');
            }
        }
        return out.toString();
    }
}
