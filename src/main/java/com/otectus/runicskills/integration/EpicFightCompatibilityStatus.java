package com.otectus.runicskills.integration;

import com.otectus.runicskills.common.combat.TwoHandedWielding;
import com.otectus.runicskills.handler.HandlerCommonConfig;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Runtime compatibility and capability ledger for Epic Fight and three-mod coexistence
 * (Epic Fight + ParCool + Official Epic ParCool).
 */
public final class EpicFightCompatibilityStatus {

    public enum State {
        ABSENT,
        VERIFIED,
        COMPATIBLE_API,
        UNSUPPORTED_VERSION,
        DISABLED_BY_CONFIG,
        FAILED
    }

    private static volatile boolean adapterInstalled;
    private static volatile String failureNote = "";

    private EpicFightCompatibilityStatus() {
    }

    public static void markInstalled() {
        adapterInstalled = true;
        failureNote = "";
    }

    public static void markFailed(String reason) {
        adapterInstalled = false;
        failureNote = reason == null ? "adapter initialization failed" : reason;
    }

    public static State effectiveState() {
        EpicFightPresence.Profile profile = EpicFightPresence.profile();
        if (profile == EpicFightPresence.Profile.ABSENT && !EpicFightPresence.isModLoaded()) {
            return State.ABSENT;
        }
        if (!failureNote.isEmpty()) {
            return State.FAILED;
        }
        if (profile == EpicFightPresence.Profile.UNSUPPORTED) {
            return State.UNSUPPORTED_VERSION;
        }
        if (!HandlerCommonConfig.HANDLER.instance().enableEpicFightIntegration) {
            return State.DISABLED_BY_CONFIG;
        }
        if (!adapterInstalled) {
            return State.FAILED;
        }
        return profile == EpicFightPresence.Profile.VERIFIED ? State.VERIFIED : State.COMPATIBLE_API;
    }

    public static Map<String, String> capabilities() {
        Map<String, String> caps = new LinkedHashMap<>();
        EpicFightPresence.Profile profile = EpicFightPresence.profile();
        State current = effectiveState();
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        caps.put("installed_version", EpicFightPresence.detectedVersion());
        caps.put("selected_profile", profile.name().toLowerCase());
        caps.put("effective_state", current.name().toLowerCase());
        caps.put("archive_verification", EpicFightPresence.verificationDetail());

        boolean active = current == State.VERIFIED || current == State.COMPATIBLE_API;
        if (active) {
            caps.put("attack_and_skill_gates", cfg.enableItemLocks
                    ? "active (pre-invocation SkillCastEvent + BasicAttack/ComboAttack item gates on mainhand/dual-wield/guard before stamina spend; damage-time EpicFightDamageSource#getUsedItem + mid-swing hotbar swap backstop)"
                    : "stand_down (enableItemLocks=false)");
            caps.put("sweep_deduplication",
                    "active (primary swing procs [limit_breaker, cleave, chain_lightning_strike, arcane_riposte, imbued_rhythm] claim once per animation phase; per-target outgoing modifiers scale each hit once)");
            caps.put("dodge_bridge",
                    "active (DodgeSuccessEvent opens Phantom Strike window; native Epic Fight dodge/stamina/invulnerability owned by Epic Fight)");
            caps.put("titans_grip", TwoHandedWielding.sourceNames().contains(EpicFightPresence.MOD_ID)
                    ? "active (TwoHandedWielding source via CapabilityItem offhand/two-handed rules)"
                    : "unavailable");
            caps.put("native_resources",
                    "delegated_to_epicfight (Epic Fight stamina, stun/impact, armor negation, skillbooks, and skill slots remain strictly upstream-owned)");
        } else {
            String why = !failureNote.isEmpty() ? failureNote : current.name().toLowerCase();
            caps.put("combat_adapter", "dormant (" + why + "; native Epic Fight combat remains untouched)");
        }

        if (ParCoolPresence.isModLoaded()) {
            boolean parcoolStamina = ParCoolPresence.usesParCoolStaminaForUi();
            String epicParcoolVer = EpicFightPresence.detectedEpicParCoolVersion();
            StringBuilder coex = new StringBuilder();
            coex.append("parcool=").append(ParCoolPresence.detectedVersion())
                    .append(" (").append(ParCoolPresence.profile().name().toLowerCase()).append("), ");
            coex.append("epicparcool=").append(epicParcoolVer).append(", ");
            coex.append("stamina_owner=").append(parcoolStamina
                    ? "parcool_native (ParCool stamina passives active on ParCool pool only; Epic Fight stamina untouched)"
                    : "external_or_epicfight_delegated (ParCool stamina passives auto-stand-down; single stamina pool)");
            caps.put("parcool_coexistence", coex.toString());
        }
        return caps;
    }

    public static String describe() {
        State current = effectiveState();
        String version = EpicFightPresence.detectedVersion();
        StringBuilder out = new StringBuilder("epicfight: ").append(current.name().toLowerCase());
        if (!"absent".equals(version)) {
            out.append(" (").append(version).append(')');
        }
        if (current == State.VERIFIED || current == State.COMPATIBLE_API) {
            out.append("; pre-invocation attack/skill/guard item gates, sweep primary-proc dedup, DodgeSuccess->Phantom Strike bridge, and Titan's Grip TwoHandedWielding active");
            if (EpicFightPresence.isEpicParCoolLoaded()) {
                out.append("; epicparcool ").append(EpicFightPresence.detectedEpicParCoolVersion()).append(" detected");
            }
            if (ParCoolPresence.isModLoaded()) {
                out.append("; parcool stamina passives=")
                        .append(ParCoolPresence.usesParCoolStaminaForUi() ? "parcool_pool" : "stand_down_for_external_pool");
            }
        } else if (current == State.DISABLED_BY_CONFIG) {
            out.append("; enableEpicFightIntegration is false (Runic Epic Fight hooks stand down)");
        } else if (current == State.UNSUPPORTED_VERSION) {
            out.append("; ").append(EpicFightPresence.verificationDetail());
        } else if (current == State.FAILED) {
            out.append("; ").append(failureNote.isEmpty() ? "adapter not installed" : failureNote);
        }
        return out.toString();
    }
}
