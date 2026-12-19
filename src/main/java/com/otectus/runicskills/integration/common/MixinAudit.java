package com.otectus.runicskills.integration.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Whether every mixin the plugin approved actually merged into every target it was approved for.
 *
 * <p>The plugin's decision ({@link HookProfiles#decision}) says what Mixin was <em>told</em>; the
 * plugin's {@code postApply} records what Mixin <em>did</em> ({@link HookProfiles#merged}). A target
 * that has not been loaded yet has had nothing applied to it, so the audit loads it (without
 * initialising it) and looks again: a mixin that is approved and still not merged is a hook that
 * silently did not happen, which is a verification failure rather than a supported feature.
 *
 * <p>Runs in whatever jar is installed, so a run against the packaged artifact audits the packaged
 * mixins, not the development classpath.
 */
public final class MixinAudit {
    private MixinAudit() {}

    public record Row(String mixin, String simpleName, HookProfiles.Decision decision, String detail,
                      Set<String> targets, Set<String> merged, List<String> failures) {
        /** Approved and merged everywhere, or not approved at all (with its reason). */
        public boolean verified() {
            return decision != HookProfiles.Decision.APPLIED || failures.isEmpty();
        }
    }

    private static volatile List<Row> last = List.of();

    /** Audits every mixin Mixin asked the plugin about. Safe to call more than once. */
    public static List<Row> run() {
        ClassLoader loader = MixinAudit.class.getClassLoader();
        Map<String, String> details = HookProfiles.decisions();
        List<Row> rows = new ArrayList<>();
        for (Map.Entry<String, Set<String>> entry : HookProfiles.targets().entrySet()) {
            String mixin = entry.getKey();
            String simple = mixin.substring(mixin.lastIndexOf('.') + 1);
            HookProfiles.Decision decision = HookProfiles.decision(simple).orElse(null);
            List<String> failures = new ArrayList<>();
            if (decision == null) failures.add("the plugin recorded no decision");
            if (decision == HookProfiles.Decision.APPLIED) {
                for (String target : entry.getValue()) {
                    if (HookProfiles.merged(mixin).contains(target)) continue;
                    try {
                        Class.forName(target, false, loader);
                    } catch (Throwable failure) {
                        failures.add(target + " could not be loaded: " + failure);
                        continue;
                    }
                    if (!HookProfiles.merged(mixin).contains(target)) failures.add("not merged into " + target);
                }
            }
            rows.add(new Row(mixin, simple, decision, details.getOrDefault(simple, ""),
                    Set.copyOf(entry.getValue()), HookProfiles.merged(mixin), List.copyOf(failures)));
        }
        last = List.copyOf(rows);
        return last;
    }

    /** The rows of the most recent {@link #run}, empty before the first. */
    public static List<Row> last() {
        return last;
    }

    public static Optional<Row> row(String simpleName) {
        return last.stream().filter(row -> row.simpleName().equals(simpleName)).findFirst();
    }
}
