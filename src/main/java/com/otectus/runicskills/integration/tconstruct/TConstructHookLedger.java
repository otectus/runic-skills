package com.otectus.runicskills.integration.tconstruct;

import com.otectus.runicskills.integration.tconstruct.TConstructCompatibilityStatus.Capability;
import com.otectus.runicskills.mixin.RunicSkillsMixinPlugin;
import com.otectus.runicskills.common.util.MixinHookVerification;
import org.objectweb.asm.tree.ClassNode;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which Tinkers' seams <em>actually</em> got applied, as opposed to which ones this mod approved.
 *
 * <p><b>Why the mixin plugin's own answer is not enough.</b> {@code RunicSkillsMixinPlugin} records
 * a <i>decision</i>: presence, profile and config all said yes, so the mixin was offered. Whether it
 * then matched anything is a separate question, and since RS207 every injector under
 * {@code mixin/tconstruct/**} carries {@code require = 0}, so a selector that matches nothing is a
 * WARN rather than a crash. That is the right trade for a large pack — a missing Tinkers' perk is
 * never worth refusing to boot — but it turns a broken hook into a silent one unless something
 * watches. This is that something.
 *
 * <p>After class loading completes, the ledger verifies a call site for every injector. A merged
 * handler without a call is not a working hook: {@code require = 0} allows that merge to succeed.
 * The plugin records target nodes during transformation; verification waits until MixinExtras'
 * late-applying extensions have finished modifying those same nodes.
 *
 * <p><b>The probe is what makes the reading meaningful at startup.</b> Class transformation is lazy:
 * {@code ModifiableBowItem} is not loaded until somebody fires a bow, so asking this ledger during
 * mod construction would report every hook missing on a perfectly healthy install. {@link #probe()}
 * forces each approved target to load, which forces its mixins to apply, so the answer is complete
 * by the time the bootstrap publishes a status. It uses the three-argument
 * {@code Class.forName(name, false, loader)} on purpose: the one-argument overload initialises the
 * class, and running a Tinkers' {@code <clinit>} from inside this mod's construction is a way to
 * reorder static registry initialisation for no benefit at all. Loading without initialising is
 * enough — mixins are applied by the class loader, not by the static initialiser.
 */
public final class TConstructHookLedger {

    /** Simple names of the mixins Mixin reported as applied. Written from the transforming thread. */
    private static final Set<String> APPLIED = ConcurrentHashMap.newKeySet();
    private static final Map<String, List<String>> UNMATCHED = new ConcurrentHashMap<>();
    private record Pending(ClassNode mixin, ClassNode target) {}
    private static final Map<String, Pending> PENDING = new ConcurrentHashMap<>();

    /**
     * Every core Tinkers'-targeting mixin and the class it injects into.
     *
     * <p>String literals rather than class literals, for the same reason the whole package is
     * reached by name: a constant-pool entry for a {@code slimeknights} type here would be resolved
     * on an install that has no Tinkers' at all. Ordered so the startup line and the probe both
     * report in a stable sequence.
     */
    private static final Map<String, String> TARGETS = new LinkedHashMap<>();
    private static final Map<String, String> ADDON_TARGETS = Map.of(
            "MixManaModifier", "tcintegrations.items.modifiers.traits.ManaModifier",
            "MixArsNouveauBaseModifier", "tcintegrations.items.modifiers.ArsNouveauBaseModifier",
            "MixToolAttackUtil", "slimeknights.tconstruct.library.tools.helper.ToolAttackUtil",
            "MixToolLevellingUtil", "pyre.tinkerslevellingaddon.util.ToolLevellingUtil",
            "MixToolEnergyUtil", "com.c2h6s.etstlib.util.ToolEnergyUtil");

    /**
     * Which mixins each capability may rest on.
     *
     * <p>Listed per capability rather than one-to-one for two reasons. Some capabilities rest on
     * more than one seam: a native station take is observed at the block entity and the result is
     * transformed in the lazy result container, and a workshop covers both melting and casting.
     * Reporting either pair as available while half of it is missing would make the diagnostic an
     * unreliable answer about itself. And one seam has two shapes: the wear redirect exists once for
     * the 3.11 body of {@code ToolDamageUtil.damage} and once for the 3.12 overload that replaced
     * it, so both are listed here and {@link TConstructProfile#allowsMixin} says which one counts
     * on the running line — see {@link #required(Capability, TConstructProfile)}.
     */
    private static final Map<Capability, List<String>> REQUIRED = new EnumMap<>(Capability.class);

    static {
        TARGETS.put("MixToolDamageUtil",
                "slimeknights.tconstruct.library.tools.helper.ToolDamageUtil");
        TARGETS.put("MixToolDamageUtil312",
                "slimeknights.tconstruct.library.tools.helper.ToolDamageUtil");
        TARGETS.put("MixToolHarvestLogic",
                "slimeknights.tconstruct.library.tools.helper.ToolHarvestLogic");
        TARGETS.put("MixTinkerStationBlockEntity",
                "slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity");
        TARGETS.put("MixLazyResultContainer",
                "slimeknights.tconstruct.tables.block.entity.inventory.LazyResultContainer");
        TARGETS.put("MixModifiableBowItem",
                "slimeknights.tconstruct.library.tools.item.ranged.ModifiableBowItem");
        TARGETS.put("MixModifiableCrossbowItem",
                "slimeknights.tconstruct.library.tools.item.ranged.ModifiableCrossbowItem");
        TARGETS.put("MixThrownTool", "slimeknights.tconstruct.tools.entity.ThrownTool");
        TARGETS.put("MixThrowingModule",
                "slimeknights.tconstruct.tools.modules.interaction.ThrowingModule");
        TARGETS.put("MixMeltingModule",
                "slimeknights.tconstruct.smeltery.block.entity.module.MeltingModule");
        TARGETS.put("MixCastingBlockEntity",
                "slimeknights.tconstruct.smeltery.block.entity.CastingBlockEntity");

        REQUIRED.put(Capability.WEAR_AVOIDANCE, List.of("MixToolDamageUtil", "MixToolDamageUtil312"));
        REQUIRED.put(Capability.HARVEST_AOE, List.of("MixToolHarvestLogic"));
        REQUIRED.put(Capability.STATION_TRANSACTIONS,
                List.of("MixTinkerStationBlockEntity", "MixLazyResultContainer"));
        REQUIRED.put(Capability.PROJECTILES, List.of("MixModifiableBowItem",
                "MixModifiableCrossbowItem", "MixThrownTool", "MixThrowingModule"));
        REQUIRED.put(Capability.WORKSHOP, List.of("MixMeltingModule", "MixCastingBlockEntity"));
    }

    private TConstructHookLedger() {
    }

    /**
     * Holds the actual mutable target through the remainder of its transformation. Plugin
     * postApply precedes MixinExtras' extension postApply: WrapMethod/WrapOperation calls do not
     * exist yet at that point. References are released once the startup probe finishes loading it.
     */
    public static void recordTarget(String mixinClassName, ClassNode mixin, ClassNode target) {
        if (mixinClassName != null && mixin != null && target != null) {
            PENDING.put(mixinClassName, new Pending(mixin, target));
        }
    }

    /**
     * Records that {@code mixinClassName} was applied. Called from the mixin plugin's
     * {@code postApply}, and from nowhere else.
     */
    public static void recordApplied(String mixinClassName, List<String> missingHandlers) {
        if (mixinClassName == null) return;
        int dot = mixinClassName.lastIndexOf('.');
        String name = dot >= 0 ? mixinClassName.substring(dot + 1) : mixinClassName;
        if (missingHandlers.isEmpty()) {
            APPLIED.add(name);
            UNMATCHED.remove(name);
        } else {
            APPLIED.remove(name);
            UNMATCHED.put(name, List.copyOf(missingHandlers));
        }
    }

    /** Whether Mixin reported the named mixin as applied. */
    public static boolean applied(String simpleName) {
        return APPLIED.contains(simpleName);
    }

    /**
     * Loads every approved Tinkers' target so its mixins are applied before anything reads the
     * ledger.
     *
     * <p>A target the plugin refused is skipped rather than probed: loading it would prove only
     * that Tinkers' ships the class, which was never in doubt. A target that fails to load is
     * skipped silently — the ledger simply will not hold it, which is exactly the state the
     * diagnostic then reports, and throwing here would turn a missing perk into a failed mod load.
     */
    public static void probe() {
        probe(TARGETS);
        probe(ADDON_TARGETS);
        PENDING.forEach((name, pending) -> {
            recordApplied(name, MixinHookVerification.missingHandlers(pending.mixin, pending.target));
            PENDING.remove(name, pending);
        });
    }

    private static void probe(Map<String, String> targets) {
        ClassLoader loader = TConstructHookLedger.class.getClassLoader();
        for (Map.Entry<String, String> hook : targets.entrySet()) {
            if (!RunicSkillsMixinPlugin.tconstructMixinApplied(hook.getKey())) continue;
            try {
                // Three-argument form with initialize = false: load and transform, do not run
                // Tinkers' static initialisers from inside this mod's construction.
                Class.forName(hook.getValue(), false, loader);
            } catch (ClassNotFoundException | RuntimeException | LinkageError ignored) {
                // A partially transformed class that could not load is never a working hook.
                PENDING.keySet().removeIf(name -> name.equals(hook.getKey())
                        || name.endsWith("." + hook.getKey()));
                recordApplied(hook.getKey(), List.of("target class could not be loaded"));
            }
        }
    }

    /** Describes an optional add-on injector's verified failure, if any. */
    public static String hookProblem(String mixin) {
        if (applied(mixin)) return null;
        if (UNMATCHED.containsKey(mixin)) return "no target call for " + String.join(", ", UNMATCHED.get(mixin));
        return RunicSkillsMixinPlugin.tconstructMixinApplied(mixin)
                ? "the target did not transform successfully"
                : RunicSkillsMixinPlugin.tconstructMixinReason(mixin);
    }

    /**
     * The seams {@code capability} rests on under {@code profile}: the mixins the profile allows,
     * out of everything the capability lists. Empty when the profile verified none of them — which
     * is the bootstrap's cue to report {@code VERSION_UNVERIFIED} rather than ask whether a hook
     * that was never offered applied.
     */
    public static List<String> required(Capability capability, TConstructProfile profile) {
        List<String> all = REQUIRED.get(capability);
        if (all == null || profile == null) return List.of();
        return all.stream().filter(profile::allowsMixin).toList();
    }

    /** Whether {@code profile} verified at least one seam for {@code capability}. */
    public static boolean verified(Capability capability, TConstructProfile profile) {
        return !required(capability, profile).isEmpty();
    }

    /** {@link #hookProblem(Capability, TConstructProfile)} for the published profile. */
    public static String hookProblem(Capability capability) {
        return hookProblem(capability, TConstructCompatibilityStatus.current().profile());
    }

    /**
     * Why {@code capability}'s seams are unusable under {@code profile}, or {@code null} when every
     * one of them applied.
     *
     * <p>Two different failures, told apart because they have different fixes: the plugin declining
     * to offer a mixin is a presence, version or config matter and the plugin already holds the
     * sentence for it; a mixin that was offered and never reached {@code postApply} is an upstream
     * shape change, and the only honest thing to say is which one and that it did not match. A
     * capability with no seam verified on this profile is a third thing — not a hook problem but
     * a version the seam was never read on — and says so in one sentence.
     */
    public static String hookProblem(Capability capability, TConstructProfile profile) {
        if (REQUIRED.get(capability) == null) return null;
        List<String> required = required(capability, profile);
        if (required.isEmpty()) {
            return "no seam for " + capability + " is verified on profile " + profile;
        }
        StringBuilder problems = new StringBuilder();
        for (String mixin : required) {
            if (applied(mixin)) continue;
            if (problems.length() > 0) problems.append("; ");
            problems.append("the ").append(mixin).append(" hook did not apply: ");
            if (UNMATCHED.containsKey(mixin)) {
                problems.append("no target call for ").append(String.join(", ", UNMATCHED.get(mixin)));
            } else {
                problems.append(RunicSkillsMixinPlugin.tconstructMixinApplied(mixin)
                        ? "it was offered to " + TARGETS.get(mixin) + " but did not transform successfully"
                        : RunicSkillsMixinPlugin.tconstructMixinReason(mixin));
            }
        }
        return problems.length() == 0 ? null : problems.toString();
    }

    /**
     * How many core hooks applied, out of how many {@code profile} allows. The startup line's
     * summary figure: {@code 10/10} on 3.11, {@code 3/3} on 3.12, {@code 0/0} on an unrecognised
     * build — the denominator is what this release claims for the line, so a shortfall is always
     * a hook that was offered and failed, never one that was deliberately withheld.
     */
    public static String appliedCount(TConstructProfile profile) {
        int applied = 0;
        int allowed = 0;
        for (String mixin : TARGETS.keySet()) {
            if (profile == null || !profile.allowsMixin(mixin)) continue;
            allowed++;
            if (applied(mixin)) applied++;
        }
        return applied + "/" + allowed;
    }
}
