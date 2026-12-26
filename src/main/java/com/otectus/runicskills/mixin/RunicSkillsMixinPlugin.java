package com.otectus.runicskills.mixin;

import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.common.HookProfiles;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Gates optional-mod-targeting mixins (since 1.3.1).
 * <p>
 * For mixins whose target class is owned by an <i>optional</i> dependency
 * (BetterCombat, PointBlank), Mixin's bytecode lookup against the missing
 * target class produces a Forge {@code TransformingClassLoader}
 * "Error loading class" WARN at startup. {@code @Pseudo} (added in 1.2.1)
 * silences Mixin's own "@Mixin target was not found" WARN but not this
 * earlier classloader WARN — see the 1.3.1 changelog entry. Returning
 * {@code false} from {@link #shouldApplyMixin} prevents Mixin from ever
 * requesting the target's bytecode, eliminating the WARN at the source.
 * <p>
 * Integrations with a verified hook profile carry a further condition beyond presence: the installed
 * artifact must be the exact file the hooks were read against (its version and SHA-256, pinned in
 * {@code IntegrationModule}). Injecting into bytecode nobody has read is how a compatibility layer
 * turns into a crash on somebody else's update, so an unrecognised build gets none of those mixins
 * and its status reports the unverified artifact instead.
 * <p>
 * NeoForge 1.21.1 edition: the Tinkers' Construct and T.O. Magic 'n Extras mixins are not in this
 * build (see {@code integration.OmittedIntegrations}), so their gates are gone too. Production runs
 * with Mojang names, so no refmap is involved ({@link #getRefMapperConfig} returns {@code null}).
 */
public class RunicSkillsMixinPlugin implements IMixinConfigPlugin {

    private static boolean isModPresent(String modId) {
        // LoadingModList is the canonical "mod list available before construct" path: ModList does
        // not exist yet when Mixin asks.
        LoadingModList list = LoadingModList.get();
        return list != null && list.getModFileById(modId) != null;
    }

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return shouldApplyMixinDecision(targetClassName, mixinClassName, StackRepresentationProvider::decision);
    }

    public boolean shouldApplyMixin(String targetClassName, String mixinClassName,
            java.util.function.Supplier<StackRepresentationProvider> stackProvider) {
        int dot = mixinClassName.lastIndexOf('.');
        String simple = dot >= 0 ? mixinClassName.substring(dot + 1) : mixinClassName;
        HookProfiles.recordTarget(mixinClassName, targetClassName);
        StackRepresentationProvider resolvedStack = isStackGatedMixin(simple) ? stackProvider.get() : null;
        boolean apply = switch (simple) {
            case "MixCreativeSlotCodec"      -> resolvedStack.ownsNetworkCount() && resolvedStack.grantsPackMuleCapacity();
            case "MixPackMulePacketListener", "MixPackMuleMenu",
                 "MixInvWrapper"             -> resolvedStack.grantsPackMuleCapacity();
            default                          -> decideNonStack(simple);
        };
        recordDecision(simple, apply, resolvedStack != null ? "stack representation " + resolvedStack : null);
        return apply;
    }

    public boolean shouldApplyMixinDecision(String targetClassName, String mixinClassName,
            java.util.function.Supplier<StackRepresentationProvider.Decision> stackDecision) {
        // Match on the simple name so the package path stays internal. Never resolve stack
        // ownership for unrelated mixins — resolve lazily at the first affected stack target.
        int dot = mixinClassName.lastIndexOf('.');
        String simple = dot >= 0 ? mixinClassName.substring(dot + 1) : mixinClassName;
        HookProfiles.recordTarget(mixinClassName, targetClassName);
        StackRepresentationProvider.Decision decision = isStackGatedMixin(simple) ? stackDecision.get() : null;
        boolean apply = switch (simple) {
            // Couple the expanded creative decoder to the server destination placement check so a
            // widened creative decode path can never be active without server authorization.
            case "MixCreativeSlotCodec"      -> decision.ownsCreativeDecode() && decision.ownsCreativePlacement();
            case "MixPackMulePacketListener" -> decision.ownsCreativePlacement();
            case "MixPackMuleMenu"           -> decision.appliesMenuCapacityHooks();
            case "MixInvWrapper"             -> decision.appliesWrapperCapacityHooks();
            default                          -> decideNonStack(simple);
        };
        String stackDetail = decision == null ? null
                : "stack representation " + decision.provider() + " (" + decision.primaryOwnerModId() + ")";
        recordDecision(simple, apply, stackDetail);
        return apply;
    }

    private static boolean isStackGatedMixin(String simple) {
        return switch (simple) {
            case "MixCreativeSlotCodec", "MixPackMulePacketListener",
                 "MixPackMuleMenu", "MixInvWrapper" -> true;
            default -> false;
        };
    }

    /** Reports selected vs verified-merged status for a stack-gated mixin. */
    public static String stackMixinStatus(String simpleName) {
        var decision = HookProfiles.decision(simpleName);
        if (decision.isEmpty()) return "not queried";
        if (decision.get() != HookProfiles.Decision.APPLIED) return "skipped (" + decision.get() + ")";
        String full = "com.otectus.runicskills.mixin." + simpleName;
        return !HookProfiles.merged(full).isEmpty()
                ? "selected & verified merged"
                : "selected (target not yet loaded)";
    }

    private static void recordDecision(String simple, boolean apply, String stackDetail) {
        // Profiled mixins have already recorded the specific reason; everything else gets one here,
        // so the audit sees a decision for every mixin Mixin asked about. A profile can match and a
        // further condition still refuse (Codex's restart-required switch); the refusal wins.
        if (!apply && HookProfiles.decision(simple).orElse(null) == HookProfiles.Decision.APPLIED) {
            HookProfiles.record(simple, skippedBecause(simple), detail(simple, false, stackDetail));
        }
        HookProfiles.recordIfAbsent(simple, apply ? HookProfiles.Decision.APPLIED : skippedBecause(simple),
                detail(simple, apply, stackDetail));
    }

    private static boolean decideNonStack(String simple) {
        return switch (simple) {
            // Titan's Grip's off-hand reveal lives with Better Combat, the mod that hides the slot.
            // Apprentice's Codex's spell dispenser has a second condition: the operator has to want
            // the integration. enableApprenticeCodexIntegration is therefore a restart-required flag
            // — no config toggle can hot-unload a mixin, and pretending otherwise is worse than
            // saying so.
            case "MixSpellDispenserCastHelper" -> profiled(simple) && codexEnabled();
            case "MixParCoolParkourability", "MixParCoolActionCapabilities",
                 "MixParCoolGuiHelper", "MixParCoolSettingScreen" -> applyParCoolV4(simple);
            case "MixParCoolV3Parkourability", "MixParCoolV3ActionInfo",
                 "MixParCoolV3PlayerDamageHandler", "MixParCoolV3ActionStatePayload" -> applyParCoolV3(simple);
            // Four-mod hooks: the installed file must be the inspected artifact (version and SHA-256).
            // The lists live in HookProfiles so the status report attributes them to the same mod.
            // The T.O. companion branch of the Swords condition is gone with the T.O. integration (omitted).
            default -> HookProfiles.SIMPLY_MORE_MIXINS.contains(simple) ? verifiedMore()
                    : HookProfiles.SIMPLY_SWORDS_MIXINS.contains(simple) ? verifiedSwords()
                    : HookProfiles.TIDE_MIXINS.contains(simple) ? verifiedTide()
                    : otherwise(simple);
        };
    }

    /**
     * Every other optional-mod mixin applies to exactly the build its selectors were read against
     * (HookProfiles); anything else reports unsupported-version. A mixin with no profile targets
     * vanilla or NeoForge and always applies.
     */
    private static boolean otherwise(String simple) {
        return HookProfiles.profileOf(simple).isEmpty() || profiled(simple);
    }

    /** Why a non-profiled mixin was not applied. */
    private static HookProfiles.Decision skippedBecause(String simple) {
        return switch (simple) {
            case "MixCreativeSlotCodec", "MixPackMulePacketListener", "MixPackMuleMenu", "MixInvWrapper" -> HookProfiles.Decision.DEFERRED;
            case "MixSpellDispenserCastHelper" -> HookProfiles.Decision.DISABLED;
            case "MixParCoolParkourability", "MixParCoolActionCapabilities",
                 "MixParCoolGuiHelper", "MixParCoolSettingScreen" ->
                    !isModPresent(com.otectus.runicskills.integration.ParCoolPresence.MOD_ID)
                            ? HookProfiles.Decision.ABSENT
                            : com.otectus.runicskills.integration.ParCoolPresence.isV3Supported()
                            ? HookProfiles.Decision.DEFERRED
                            : HookProfiles.Decision.UNSUPPORTED_VERSION;
            case "MixParCoolV3Parkourability", "MixParCoolV3ActionInfo",
                 "MixParCoolV3PlayerDamageHandler", "MixParCoolV3ActionStatePayload" ->
                    !isModPresent(com.otectus.runicskills.integration.ParCoolPresence.MOD_ID)
                            ? HookProfiles.Decision.ABSENT
                            : com.otectus.runicskills.integration.ParCoolPresence.isSkillTreeSupported()
                            ? HookProfiles.Decision.DEFERRED
                            : HookProfiles.Decision.UNSUPPORTED_VERSION;
            default -> {
                String mod = HookProfiles.ownerMod(simple).orElse(null);
                if (mod == null) yield HookProfiles.Decision.ABSENT;
                yield !isModPresent(mod) || (mod.equals("simplymore") && !isModPresent("simplyswords"))
                        ? HookProfiles.Decision.ABSENT : HookProfiles.Decision.UNVERIFIED_ARTIFACT;
            }
        };
    }

    private static String detail(String simple, boolean apply, String stackDetail) {
        return switch (simple) {
            case "MixCreativeSlotCodec", "MixPackMulePacketListener", "MixPackMuleMenu", "MixInvWrapper" ->
                    stackDetail != null ? stackDetail : "stack representation";
            case "MixSpellDispenserCastHelper" -> "enableApprenticeCodexIntegration=" + codexEnabled();
            case "MixParCoolParkourability", "MixParCoolActionCapabilities",
                 "MixParCoolGuiHelper", "MixParCoolSettingScreen",
                 "MixParCoolV3Parkourability", "MixParCoolV3ActionInfo",
                 "MixParCoolV3PlayerDamageHandler", "MixParCoolV3ActionStatePayload" ->
                    com.otectus.runicskills.integration.ParCoolCompatibilityStatus.mixinDecisions()
                            .getOrDefault(simple, apply ? "applied" : "skipped");
            default -> apply ? "decided by the plugin" : "verified artifact (IntegrationModule version and SHA-256) not installed";
        };
    }

    private static boolean applyParCoolV4(String simpleName) {
        if (!isModPresent(com.otectus.runicskills.integration.ParCoolPresence.MOD_ID)) {
            com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(
                    simpleName, "parcool is not installed");
            profiled(simpleName);
            return false;
        }
        boolean profileMatches = profiled(simpleName);
        if (!profileMatches) {
            String reason = com.otectus.runicskills.integration.ParCoolPresence.isV3Supported()
                    ? "deferred to ParCool 3.4.3.3-NF profile"
                    : "ParCool version mismatch (" + com.otectus.runicskills.integration.ParCoolPresence.detectedVersion() + ")";
            com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(simpleName, reason);
            return false;
        }
        if (!com.otectus.runicskills.integration.ParCoolPresence.isSkillTreeSupported()) {
            String reason = "ParCool 4.x signature verification failed: "
                    + com.otectus.runicskills.integration.ParCoolPresence.verificationDetail();
            com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(simpleName, reason);
            HookProfiles.record(simpleName, HookProfiles.Decision.UNVERIFIED_ARTIFACT, reason);
            return false;
        }
        com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(simpleName, "applied");
        return true;
    }

    private static boolean applyParCoolV3(String simpleName) {
        if (!isModPresent(com.otectus.runicskills.integration.ParCoolPresence.MOD_ID)) {
            com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(
                    simpleName, "parcool is not installed");
            profiled(simpleName);
            return false;
        }
        boolean profileMatches = profiled(simpleName);
        if (!profileMatches) {
            String reason = com.otectus.runicskills.integration.ParCoolPresence.isSkillTreeSupported()
                    ? "deferred to ParCool 4.0.2.0 profile"
                    : "ParCool version mismatch (" + com.otectus.runicskills.integration.ParCoolPresence.detectedVersion() + ")";
            com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(simpleName, reason);
            return false;
        }
        if (!com.otectus.runicskills.integration.ParCoolPresence.isV3Supported()) {
            String reason = "ParCool 3.4.3.3-NF signature verification failed: "
                    + com.otectus.runicskills.integration.ParCoolPresence.verificationDetail();
            com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(simpleName, reason);
            HookProfiles.record(simpleName, HookProfiles.Decision.UNVERIFIED_ARTIFACT, reason);
            return false;
        }
        com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(simpleName, "applied");
        return true;
    }

    private static boolean profiled(String simple) {
        return HookProfiles.profileOf(simple)
                .map(profile -> HookProfiles.applies(simple, profile))
                .orElse(false);
    }

    /**
     * Whether the Apprentice's Codex integration is switched on, read through the server-safe
     * config holder: this runs during class transformation on both distributions and the YACL types
     * are client-only. A configuration that
     * cannot be read at all leaves the integration on, which is the field's own default.
     */
    private static boolean codexEnabled() {
        try {
            return HandlerCommonConfig.HANDLER.instance().enableApprenticeCodexIntegration;
        } catch (RuntimeException | LinkageError e) {
            return true;
        }
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    /** Record target nodes for verification after MixinExtras' late-applying extensions finish. */
    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        HookProfiles.recordMerged(mixinClassName, targetClassName);
        if (mixinClassName.contains(".mixin.parcool.")) {
            int dot = mixinClassName.lastIndexOf('.');
            String simple = dot >= 0 ? mixinClassName.substring(dot + 1) : mixinClassName;
            com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinMerged(simple, true);
        }
        if (mixinClassName.contains(".mixin.simplyswords.") || mixinClassName.endsWith(".MixAnvilMenu")) {
            com.otectus.runicskills.integration.simplyswords.SwordsHookVerification.record(mixinClassName, mixinInfo.getClassNode(0), targetClass);
        }
        if (mixinClassName.contains(".mixin.tide.")) {
            com.otectus.runicskills.integration.tide.TideHookVerification.record(mixinClassName, mixinInfo.getClassNode(0), targetClass);
        }
    }

    private static boolean verifiedTide() {
        if (!isModPresent("tide")) return false;
        var file = LoadingModList.get().getModFileById("tide");
        var module = com.otectus.runicskills.integration.common.IntegrationModule.TIDE;
        return file.getMods().stream().anyMatch(mod -> "tide".equals(mod.getModId()) && module.version.equals(mod.getVersion().toString()))
                && module.sha256.equals(com.otectus.runicskills.integration.common.IntegrationRuntime.sha256(file.getFile().getFilePath()));
    }
    private static boolean verifiedMore() {
        if(!verifiedSwords() || !isModPresent("simplymore"))return false;
        var module=com.otectus.runicskills.integration.common.IntegrationModule.SIMPLY_MORE;
        var file=LoadingModList.get().getModFileById("simplymore");
        return module.sha256.equals(com.otectus.runicskills.integration.common.IntegrationRuntime.sha256(file.getFile().getFilePath()));
    }
    private static boolean verifiedSwords() {
        if (!isModPresent("simplyswords")) return false;
        var file = LoadingModList.get().getModFileById("simplyswords");
        var module = com.otectus.runicskills.integration.common.IntegrationModule.SIMPLY_SWORDS;
        return file.getMods().stream().anyMatch(mod -> "simplyswords".equals(mod.getModId()) && module.version.equals(mod.getVersion().toString()))
                && module.sha256.equals(com.otectus.runicskills.integration.common.IntegrationRuntime.sha256(file.getFile().getFilePath()));
    }
}
