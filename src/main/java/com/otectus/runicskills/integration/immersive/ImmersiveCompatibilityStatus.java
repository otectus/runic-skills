package com.otectus.runicskills.integration.immersive;

import com.otectus.runicskills.integration.ImmersivePresence;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * What the Immersive integration actually did for each mod of the series, recorded so the diagnostics
 * can say so rather than infer it.
 *
 * <p>One row per mod id: absent, active, switched off, or failed to initialise — plus, for an active
 * one, every seam it wanted and whether the installed sibling has it. Written by the bootstraps during
 * mod construction; read by the startup log line, by {@code /skills integrations status} and by the
 * gametests. Common code, so it names no Immersive class: the seams are {@link ImmersiveSeams.Seam}
 * constants, which are strings.
 */
public final class ImmersiveCompatibilityStatus {
    public enum State {
        /** The mod is not installed. */
        ABSENT,
        /** The bootstrap ran and its bridges are registered. */
        ACTIVE,
        /** The mod is installed but its {@code enableImmersive<Mod>Integration} switch was off when it loaded. */
        DISABLED_BY_CONFIG,
        /** The bootstrap threw; {@code tryLoadIntegration} logged it and the mod is ungated and unrewarded. */
        FAILED
    }

    /** One mod's row. Seams missing on the installed build are listed so the log can name the version gap. */
    public record Row(String modId, State state, String version, Map<ImmersiveSeams.Seam, Boolean> seams, String note) {
        public Row {
            // Keyed by the enum class explicitly: EnumMap's copy constructor cannot infer the key type
            // from an empty plain map and throws, and an absent mod's row has no seams at all.
            EnumMap<ImmersiveSeams.Seam, Boolean> copy = new EnumMap<>(ImmersiveSeams.Seam.class);
            if (seams != null) copy.putAll(seams);
            seams = Collections.unmodifiableMap(copy);
            note = note == null ? "" : note;
        }

        public List<ImmersiveSeams.Seam> missingSeams() {
            return seams.entrySet().stream().filter(e -> !e.getValue()).map(Map.Entry::getKey).toList();
        }

        public String describe() {
            StringBuilder out = new StringBuilder(modId).append(": ").append(state.name().toLowerCase());
            if (!version.isEmpty()) out.append(" (").append(version).append(')');
            List<ImmersiveSeams.Seam> missing = missingSeams();
            if (!missing.isEmpty()) {
                out.append("; seams unavailable on this build: ").append(missing.stream()
                        .map(seam -> seam.name().toLowerCase() + " [" + seam.purpose + "]")
                        .collect(Collectors.joining(", ")));
            }
            if (!note.isEmpty()) out.append("; ").append(note);
            return out.toString();
        }
    }

    private static final Map<String, Row> ROWS = Collections.synchronizedMap(new LinkedHashMap<>());

    private ImmersiveCompatibilityStatus() {
    }

    /** Records a mod's row, replacing an earlier one for the same id. */
    public static void publish(Row row) {
        if (row != null) ROWS.put(row.modId(), row);
    }

    /** Convenience for a bootstrap: records the state with the seams it probed. */
    public static Row publish(String modId, State state, List<ImmersiveSeams.Seam> wanted, String note) {
        Map<ImmersiveSeams.Seam, Boolean> seams = new EnumMap<>(ImmersiveSeams.Seam.class);
        for (ImmersiveSeams.Seam seam : wanted) seams.put(seam, ImmersiveSeams.available(seam));
        Row row = new Row(modId, state, ImmersivePresence.version(modId).orElse(""), seams, note);
        publish(row);
        return row;
    }

    /** Every mod of the series, absent ones included, in load order. */
    public static List<Row> rows() {
        return ImmersivePresence.ALL.stream()
                .map(id -> ROWS.getOrDefault(id, new Row(id, ImmersivePresence.isLoaded(id) ? State.FAILED : State.ABSENT,
                        ImmersivePresence.version(id).orElse(""), Map.of(),
                        ImmersivePresence.isLoaded(id) ? "the bootstrap never published a row" : "")))
                .toList();
    }

    public static Row row(String modId) {
        return rows().stream().filter(r -> r.modId().equals(modId)).findFirst().orElseThrow();
    }

    public static boolean isActive(String modId) {
        return ROWS.containsKey(modId) && ROWS.get(modId).state() == State.ACTIVE;
    }

    /** Whether an active integration has a given seam; false when the integration is not active at all. */
    public static boolean supports(String modId, ImmersiveSeams.Seam seam) {
        Row row = ROWS.get(modId);
        return row != null && row.state() == State.ACTIVE && row.seams().getOrDefault(seam, false);
    }

    /** One line per mod, for the startup log and the command. */
    public static List<String> describe() {
        return rows().stream().map(Row::describe).toList();
    }

    /** Test seam. */
    public static void reset() {
        ROWS.clear();
    }
}
