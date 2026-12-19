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
        return shouldApplyMixin(targetClassName, mixinClassName, StackRepresentationProvider::selected);
    }

    public boolean shouldApplyMixin(String targetClassName, String mixinClassName,
            java.util.function.Supplier<StackRepresentationProvider> stackProvider) {
        // Match on the simple name so the package path stays internal.
        int dot = mixinClassName.lastIndexOf('.');
        String simple = dot >= 0 ? mixinClassName.substring(dot + 1) : mixinClassName;
        HookProfiles.recordTarget(mixinClassName, targetClassName);
        StackRepresentationProvider provider = stackProvider.get();
        boolean apply = decide(simple, provider);
        // Profiled mixins have already recorded the specific reason; everything else gets one here,
        // so the audit sees a decision for every mixin Mixin asked about. A profile can match and a
        // further condition still refuse (Codex's restart-required switch); the refusal wins.
        if (!apply && HookProfiles.decision(simple).orElse(null) == HookProfiles.Decision.APPLIED) {
            HookProfiles.record(simple, skippedBecause(simple), detail(simple, false, provider));
        }
        HookProfiles.recordIfAbsent(simple, apply ? HookProfiles.Decision.APPLIED : skippedBecause(simple),
                detail(simple, apply, provider));
        return apply;
    }

    private static boolean decide(String simple, StackRepresentationProvider stackProvider) {
        return switch (simple) {
            // Stack-count representation. Exactly one mod may encode a count into item NBT and item
            // packets; two @Redirects on one instruction is a hard application failure and two
            // @ModifyVariables on one store is a silently wrong count. The owner is decided once
            // from the same pre-construct mod list used above, before either target transforms.
            // NeoForge 1.21.1: item packets already carry counts as a lossless VarInt, so the only
            // count hook left on the wire is the creative-slot codec's 1..99 validation.
            case "MixCreativeSlotCodec"      -> stackProvider.ownsNetworkCount();
            // Pack Mule's capacity seams. Every hook in these three classes exists only to raise a
            // player slot's limit, so when the perk is deferred they have nothing left to do — and
            // leaving them applied is not neutral. MixPackMulePacketListener's @ModifyConstant on the
            // 64 in handleSetCreativeModeSlot claims the same constant as Bigger Stacks'
            // ServerGamePacketListenerImplMixin or Mega Stacks' ServerPlayNetworkHandlerMixin: Mixin
            // skips the second modifier with a conflict WARN, its injector then fails its own (0/1)
            // injection check, and class transformation aborts during Items.<clinit>. The other two
            // substitute their own arithmetic for vanilla's, bypassing the Container.getMaxStackSize
            // and IItemHandler.getSlotLimit rewrites a foreign provider may have installed. Mixins
            // that also carry non-capacity duties — MixSlot's item locks, MixInventory's death-drop
            // ownership recovery, MixPackMuleDrops' canceled-toss recovery — stay applied and
            // neutralise their capacity branch internally instead.
            case "MixPackMulePacketListener", "MixPackMuleMenu",
                 "MixInvWrapper"             -> stackProvider.grantsPackMuleCapacity();
            // Titan's Grip's off-hand reveal lives with Better Combat, the mod that hides the slot.
            // Apprentice's Codex's spell dispenser has a second condition: the operator has to want
            // the integration. enableApprenticeCodexIntegration is therefore a restart-required flag
            // — no config toggle can hot-unload a mixin, and pretending otherwise is worse than
            // saying so.
            case "MixSpellDispenserCastHelper" -> profiled(simple) && codexEnabled();
            case "MixParCoolParkourability", "MixParCoolActionCapabilities",
                 "MixParCoolGuiHelper", "MixParCoolSettingScreen" -> applyParCool(simple);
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
                            ? HookProfiles.Decision.ABSENT : HookProfiles.Decision.UNSUPPORTED_VERSION;
            default -> {
                String mod = HookProfiles.ownerMod(simple).orElse(null);
                if (mod == null) yield HookProfiles.Decision.ABSENT;
                yield !isModPresent(mod) || (mod.equals("simplymore") && !isModPresent("simplyswords"))
                        ? HookProfiles.Decision.ABSENT : HookProfiles.Decision.UNVERIFIED_ARTIFACT;
            }
        };
    }

    private static String detail(String simple, boolean apply, StackRepresentationProvider stackProvider) {
        return switch (simple) {
            case "MixCreativeSlotCodec", "MixPackMulePacketListener", "MixPackMuleMenu", "MixInvWrapper" ->
                    "stack representation " + stackProvider;
            case "MixSpellDispenserCastHelper" -> "enableApprenticeCodexIntegration=" + codexEnabled();
            case "MixParCoolParkourability", "MixParCoolActionCapabilities",
                 "MixParCoolGuiHelper", "MixParCoolSettingScreen" ->
                    com.otectus.runicskills.integration.ParCoolCompatibilityStatus.mixinDecisions()
                            .getOrDefault(simple, apply ? "applied" : "skipped");
            default -> apply ? "decided by the plugin" : "verified artifact (IntegrationModule version and SHA-256) not installed";
        };
    }

    private static boolean applyParCool(String simpleName) {
        if (!isModPresent(com.otectus.runicskills.integration.ParCoolPresence.MOD_ID)) {
            com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(
                    simpleName, "parcool is not installed");
            return false;
        }
        if (!com.otectus.runicskills.integration.ParCoolPresence.isSkillTreeSupported()) {
            com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(
                    simpleName, "ParCool 4.x SkillTree API not present");
            return false;
        }
        if (!profiled(simpleName)) {
            com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(
                    simpleName, "ParCool version mismatch ("
                            + com.otectus.runicskills.integration.ParCoolPresence.detectedVersion() + ")");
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
