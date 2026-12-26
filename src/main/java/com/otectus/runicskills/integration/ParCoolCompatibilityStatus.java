package com.otectus.runicskills.integration;

import com.otectus.runicskills.handler.HandlerCommonConfig;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Runtime compatibility and hook-verification ledger for the ParCool 3.4.3.3 and 4.0.2.0 adapters.
 */
public final class ParCoolCompatibilityStatus {

    public enum State {
        ABSENT,
        V3_VERIFIED,
        V4_VERIFIED,
        /** Retained alias for tests/callers checking active integration regardless of v3/v4 profile. */
        ACTIVE,
        UNSUPPORTED_VERSION,
        DISABLED_BY_CONFIG,
        FAILED
    }

    /** Status note while the v4 adapter owns ParCool's Skill Tree with action gating on. */
    public static final String V4_ACTIVE_NOTE =
            "ParCool 4.x Skill Tree transferred to Runic Skills (22/22 action perks, 3/3 passives, 3 gear locks)";

    /** Status note while the v3 adapter runs Runic-managed optional action gating on ParCool 3.4.3.3. */
    public static final String V3_ACTIVE_NOTE =
            "ParCool 3.4.3.3 Runic optional parkour action gating active (no native Skill Tree in 3.x; "
                    + "21/22 action perks active, parcool_castaway dormant; 2/3 stamina passives active, "
                    + "parcool_fast_run_speed dormant; 0 v3 gear items)";

    public static final String ACTIVE_NOTE = V4_ACTIVE_NOTE;

    public static final List<String> V4_MIXINS = List.of(
            "MixParCoolParkourability",
            "MixParCoolActionCapabilities",
            "MixParCoolClientProxy",
            "MixParCoolSettingScreen"
    );

    public static final List<String> V3_MIXINS = List.of(
            "MixParCoolV3Parkourability",
            "MixParCoolV3ActionInfo",
            "MixParCoolV3PlayerDamageHandler",
            "MixParCoolV3SyncActionState"
    );

    private static volatile State state = State.ABSENT;
    private static volatile String note = "";
    private static final Map<String, String> MIXIN_DECISIONS =
            Collections.synchronizedMap(new LinkedHashMap<>());
    private static final Set<String> MIXIN_MERGED = ConcurrentHashMap.newKeySet();
    private static final Set<String> MIXIN_FAILED_VERIFY = ConcurrentHashMap.newKeySet();

    private ParCoolCompatibilityStatus() {
    }

    public static void recordMixinDecision(String simpleName, String verdict) {
        if (simpleName != null && verdict != null) {
            MIXIN_DECISIONS.put(simpleName, verdict);
        }
    }

    public static void recordMixinMerged(String simpleName, boolean injectorVerified) {
        if (simpleName == null) return;
        if (injectorVerified) {
            MIXIN_MERGED.add(simpleName);
            MIXIN_FAILED_VERIFY.remove(simpleName);
        } else {
            MIXIN_FAILED_VERIFY.add(simpleName);
        }
    }

    public static boolean isMixinVerifiedMerged(String simpleName) {
        return simpleName != null && MIXIN_MERGED.contains(simpleName) && !MIXIN_FAILED_VERIFY.contains(simpleName);
    }

    public static void publish(State newState, String newNote) {
        state = newState != null ? newState : State.ABSENT;
        note = newNote == null ? "" : newNote;
    }

    public static State effectiveState() {
        ParCoolPresence.Profile profile = ParCoolPresence.profile();
        if (profile == ParCoolPresence.Profile.ABSENT && !ParCoolPresence.isModLoaded()) {
            return State.ABSENT;
        }
        if (!MIXIN_FAILED_VERIFY.isEmpty() || state == State.FAILED) {
            return State.FAILED;
        }
        if (profile == ParCoolPresence.Profile.UNSUPPORTED || state == State.UNSUPPORTED_VERSION) {
            return State.UNSUPPORTED_VERSION;
        }
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        if (!cfg.enableParCoolIntegration) {
            return State.DISABLED_BY_CONFIG;
        }
        return switch (profile) {
            case V4_VERIFIED -> State.V4_VERIFIED;
            case V3_VERIFIED -> State.V3_VERIFIED;
            default -> State.UNSUPPORTED_VERSION;
        };
    }

    public static State state() {
        return effectiveState();
    }

    public static Map<String, String> mixinDecisions() {
        return Map.copyOf(MIXIN_DECISIONS);
    }

    public static Set<String> mergedMixins() {
        return Set.copyOf(MIXIN_MERGED);
    }

    /** Structured capability report for {@code /skills integrations status|validate|dump}. */
    public static Map<String, String> capabilities() {
        Map<String, String> caps = new LinkedHashMap<>();
        ParCoolPresence.Profile profile = ParCoolPresence.profile();
        State current = effectiveState();
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        caps.put("installed_version", ParCoolPresence.detectedVersion());
        caps.put("selected_profile", profile.name().toLowerCase());
        caps.put("effective_state", current.name().toLowerCase());
        caps.put("archive_verification", ParCoolPresence.verificationDetail());

        if (current == State.V4_VERIFIED) {
            caps.put("native_skill_tree", "replaced_by_runic (XP unlock blocked, Skill Tree GUI redirected)");
            caps.put("action_gating", cfg.enableParCoolActionGating
                    ? "active (22/22 actions gated; prerequisites=" + cfg.parcoolEnforceSkillTreePrerequisites
                            + ", counts_toward_budget=" + cfg.parcoolPerksCountTowardBudget + ")"
                    : "disabled_by_config (all 22 actions unlocked)");
            boolean parcoolStamina = ParCoolPresence.usesParCoolStaminaForUi();
            caps.put("stamina_passives", parcoolStamina
                    ? "active (parcool_max_stamina, parcool_stamina_recovery)"
                    : "stand_down (non-ParCool stamina mode active)");
            caps.put("speed_passive", "active (parcool_fast_run_speed)");
            caps.put("gear_locks", cfg.enableParCoolLockItems
                    ? "active (typed gates: traceur_gloves, traceur_boots, grappling_hook)"
                    : "disabled_by_config");
        } else if (current == State.V3_VERIFIED) {
            caps.put("native_skill_tree", "not_applicable (ParCool 3.4.3.3 has no native Skill Tree)");
            caps.put("action_gating", cfg.enableParCoolActionGating
                    ? "active (21/22 actions gated via ActionInfo.can + server Dodge/Breakfall/HideInBlock/FastRun/SyncActionStateMessage; "
                            + "dormant: parcool_castaway [added in ParCool 4.0]; prerequisites="
                            + cfg.parcoolEnforceSkillTreePrerequisites
                            + ", counts_toward_budget=" + cfg.parcoolPerksCountTowardBudget + ")"
                    : "disabled_by_config (all native 3.4.3.3 actions allowed)");
            boolean parcoolStamina = ParCoolPresence.usesParCoolStaminaForUi();
            caps.put("stamina_passives", parcoolStamina
                    ? "active (parcool_max_stamina, parcool_stamina_recovery bound to parcool:max_stamina & parcool:stamina_recovery)"
                    : "stand_down (external/non-ParCool stamina mode selected)");
            caps.put("speed_passive", "dormant (ParCool 3.4.3.3 has no per-player fast_run.speed attribute; saved levels retained)");
            caps.put("gear_locks", "namespace_claimed (0 gear items in ParCool 3.4.3.3; guide & ziplines ungated)");
        } else {
            caps.put("action_gating", "dormant (" + current.name().toLowerCase() + "; saved perk/passive ranks retained)");
        }

        List<String> expectedMixins = profile == ParCoolPresence.Profile.V4_VERIFIED ? V4_MIXINS
                : profile == ParCoolPresence.Profile.V3_VERIFIED ? V3_MIXINS : List.of();
        if (!expectedMixins.isEmpty()) {
            String hooks = expectedMixins.stream()
                    .map(m -> {
                        if (MIXIN_FAILED_VERIFY.contains(m)) return m + "=failed_postapply";
                        if (MIXIN_MERGED.contains(m)) return m + "=verified_merged";
                        String dec = MIXIN_DECISIONS.get(m);
                        if ("applied".equals(dec)) return m + "=selected_pending_target_load";
                        return m + "=" + (dec == null ? "not_queried" : dec);
                    })
                    .collect(Collectors.joining(", "));
            caps.put("profile_hooks", hooks);
        }
        return caps;
    }

    public static String describe() {
        String version = ParCoolPresence.detectedVersion();
        State current = effectiveState();
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        String currentNote;
        if (current == State.DISABLED_BY_CONFIG) {
            currentNote = "enableParCoolIntegration is false (saved ParCool perks/passives dormant)";
        } else if (current == State.V4_VERIFIED) {
            currentNote = cfg.enableParCoolActionGating
                    ? V4_ACTIVE_NOTE
                    : "ParCool 4.x Skill Tree disabled; enableParCoolActionGating is false, so learnable actions are ungated";
        } else if (current == State.V3_VERIFIED) {
            currentNote = cfg.enableParCoolActionGating
                    ? V3_ACTIVE_NOTE
                    : "ParCool 3.4.3.3 adapter loaded; enableParCoolActionGating is false, so actions remain natively ungated";
        } else if (current == State.UNSUPPORTED_VERSION) {
            currentNote = ParCoolPresence.verificationDetail() + "; native ParCool left untouched and learned Runic entries kept dormant";
        } else {
            currentNote = note;
        }

        StringBuilder out = new StringBuilder("parcool: ").append(current.name().toLowerCase());
        if (!"absent".equals(version)) {
            out.append(" (").append(version).append(')');
        }
        if (!currentNote.isEmpty()) {
            out.append("; ").append(currentNote);
        }
        List<String> relevant = switch (ParCoolPresence.profile()) {
            case V4_VERIFIED -> V4_MIXINS;
            case V3_VERIFIED -> V3_MIXINS;
            default -> List.copyOf(MIXIN_DECISIONS.keySet());
        };
        if (!relevant.isEmpty()) {
            long selected = relevant.stream().filter(m -> "applied".equals(MIXIN_DECISIONS.get(m))).count();
            long merged = relevant.stream().filter(MIXIN_MERGED::contains).count();
            out.append("; hooks selected ").append(selected).append('/').append(relevant.size())
                    .append(", verified_merged ").append(merged).append('/').append(relevant.size());
            String issues = relevant.stream()
                    .filter(m -> !"applied".equals(MIXIN_DECISIONS.get(m)) && MIXIN_DECISIONS.containsKey(m))
                    .map(m -> m + "=" + MIXIN_DECISIONS.get(m))
                    .collect(Collectors.joining(", "));
            if (!issues.isEmpty()) {
                out.append(" [").append(issues).append(']');
            }
        }
        return out.toString();
    }
}
