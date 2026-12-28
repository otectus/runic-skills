package com.otectus.runicskills.mixin;

import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.tconstruct.TConstructHookLedger;
import com.otectus.runicskills.integration.tconstruct.TConstructProfile;
import net.minecraftforge.forgespi.language.IModInfo;
import net.minecraftforge.fml.loading.LoadingModList;
import net.minecraftforge.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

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
 * The Tinker's Construct mixins carry a third condition beyond presence: the loaded version's
 * profile, asked <em>per mixin</em>, and a config flag. Injecting into a version whose call sites
 * this release has not read is how a compatibility layer turns into a crash on somebody else's
 * update, so {@link TConstructProfile#allowsMixin} lists what was read where — every hook on 3.11,
 * the three Tinkering durability seams on 3.12, nothing on an unrecognised build — and an operator
 * who has turned the integration off has said they do not want the bytecode changed either, which
 * is why that flag is documented as requiring a restart. Every decision here is recorded so
 * {@code TConstructCompatibilityStatus} can report what actually happened rather than what was
 * intended.
 */
public class RunicSkillsMixinPlugin implements IMixinConfigPlugin {

    /**
     * What was decided for each Tinkers'-targeting mixin, keyed by simple name.
     *
     * <p>Static and populated during class transformation, read much later during mod construction.
     * A concurrent map because Mixin applies configurations from more than one thread, and the cost
     * of a lock-free map for a handful of entries is nothing next to a diagnostic that occasionally
     * lies.
     */
    private static final Map<String, String> TCONSTRUCT_DECISIONS = new ConcurrentHashMap<>();

    /** Stack-representation / Pack Mule mixin decisions (selected vs skipped), keyed by simple name. */
    private static final Map<String, Boolean> STACK_MIXIN_SELECTED = new ConcurrentHashMap<>();

    /** Stack-representation / Pack Mule mixins verified merged in postApply, keyed by simple name. */
    private static final Set<String> STACK_MIXIN_MERGED = ConcurrentHashMap.newKeySet();

    private static final Set<String> STACK_TRACKED_MIXINS = Set.of(
            "MixItemStackCount", "MixFriendlyByteBuf", "MixPackMulePacketListener",
            "MixPackMuleMenu", "MixInvWrapper", "MixItemStack", "MixSlot",
            "MixInventory", "MixPackMuleDrops", "MixAbstractContainerMenu");

    /** Recorded reason for an applied mixin, so the map value is never null. */
    private static final String APPLIED = "applied";

    /** Whether the named stack/Pack Mule mixin was selected by the plugin (null if never asked). */
    public static Boolean stackMixinSelected(String simpleName) {
        return STACK_MIXIN_SELECTED.get(simpleName);
    }

    /** Whether the named stack/Pack Mule mixin was observed merged in postApply. */
    public static boolean stackMixinVerifiedApplied(String simpleName) {
        return STACK_MIXIN_MERGED.contains(simpleName);
    }

    /** Human-readable status distinguishing selected vs verified applied vs skipped. */
    public static String stackMixinStatus(String simpleName) {
        Boolean selected = STACK_MIXIN_SELECTED.get(simpleName);
        if (selected == null) return "not offered";
        if (!selected) return "skipped";
        return STACK_MIXIN_MERGED.contains(simpleName) ? "verified applied" : "selected (target not yet loaded)";
    }

    private static boolean isModPresent(String modId) {
        // LoadingModList is the canonical "mod list available before
        // construct" path; ModList.get() also works at mixin pre-init in
        // 1.20.1 Forge but LoadingModList is the stricter contract.
        LoadingModList list = LoadingModList.get();
        return list != null && list.getModFileById(modId) != null;
    }

    /**
     * The loaded Tinkers' profile, read from the same pre-construct mod list.
     *
     * <p>{@code ModList.get()} does not exist yet at this point, so the version comes from the mod
     * file's own {@code mods.toml} entry. The mapping from version to profile is
     * {@link TConstructProfile#of}, which is also what the bootstrap uses — one definition of "this
     * is 3.11", so the gate and the diagnostic cannot disagree.
     */
    private static TConstructProfile tconstructProfile() {
        LoadingModList list = LoadingModList.get();
        if (list == null) return TConstructProfile.UNKNOWN;
        ModFileInfo file = list.getModFileById(TConstructProfile.MOD_ID);
        if (file == null) return TConstructProfile.UNKNOWN;
        for (IModInfo mod : file.getMods()) {
            if (TConstructProfile.MOD_ID.equals(mod.getModId())) {
                return TConstructProfile.of(mod.getVersion());
            }
        }
        return TConstructProfile.UNKNOWN;
    }

    /**
     * Whether the Tinkers' integration is switched on, read through the server-safe config holder.
     *
     * <p>Never through YACL: this runs during class transformation on both distributions, and the
     * YACL types are client-only. A configuration that cannot be read at all leaves the integration
     * on, which is the field's own default — refusing to inject because a config file was missing
     * would be a silent downgrade with no way for an operator to notice it.
     */
    private static boolean tconstructEnabled() {
        try {
            return HandlerCommonConfig.HANDLER.instance().enableTConstructIntegration;
        } catch (RuntimeException | LinkageError e) {
            return true;
        }
    }

    /** Whether the named Tinkers' mixin was applied. Asked by the compatibility diagnostic. */
    public static boolean tconstructMixinApplied(String simpleName) {
        return APPLIED.equals(TCONSTRUCT_DECISIONS.get(simpleName));
    }

    /** Why the named Tinkers' mixin was not applied, or {@code "applied"} when it was. */
    public static String tconstructMixinReason(String simpleName) {
        return TCONSTRUCT_DECISIONS.getOrDefault(simpleName, "the mixin was never offered");
    }

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        int dot = mixinClassName.lastIndexOf('.');
        String simple = dot >= 0 ? mixinClassName.substring(dot + 1) : mixinClassName;
        boolean apply = shouldApplyMixinDecision(targetClassName, mixinClassName, StackRepresentationProvider::decision);
        if (STACK_TRACKED_MIXINS.contains(simple)) {
            STACK_MIXIN_SELECTED.put(simple, apply);
        }
        return apply;
    }

    boolean shouldApplyMixin(String targetClassName, String mixinClassName,
            java.util.function.Supplier<StackRepresentationProvider> stackProvider) {
        int dot = mixinClassName.lastIndexOf('.');
        String simple = dot >= 0 ? mixinClassName.substring(dot + 1) : mixinClassName;
        return switch (simple) {
            case "MixItemStackCount"         -> stackProvider.get().ownsNbtCount();
            case "MixFriendlyByteBuf"        -> stackProvider.get().ownsNetworkCount();
            case "MixPackMulePacketListener", "MixPackMuleMenu",
                 "MixInvWrapper"             -> stackProvider.get().grantsPackMuleCapacity();
            default                          -> shouldApplyNonStackMixin(simple);
        };
    }

    boolean shouldApplyMixinDecision(String targetClassName, String mixinClassName,
            java.util.function.Supplier<StackRepresentationProvider.Decision> stackDecision) {
        // Match on the simple name so the package path stays internal. Resolve stack ownership ONLY
        // when one of the five stack/Pack-Mule-gated mixins is actually offered.
        int dot = mixinClassName.lastIndexOf('.');
        String simple = dot >= 0 ? mixinClassName.substring(dot + 1) : mixinClassName;
        return switch (simple) {
            case "MixItemStackCount"         -> stackDecision.get().ownsSaveCountWrites();
            case "MixFriendlyByteBuf"        -> stackDecision.get().ownsOrdinaryPacketCounts();
            case "MixPackMulePacketListener" -> stackDecision.get().ownsCreativePlacement();
            case "MixPackMuleMenu"           -> stackDecision.get().appliesMenuCapacityHooks();
            case "MixInvWrapper"             -> stackDecision.get().appliesWrapperCapacityHooks();
            default                          -> shouldApplyNonStackMixin(simple);
        };
    }

    private static boolean shouldApplyNonStackMixin(String simple) {
        return switch (simple) {
            case "MixCounterspellCommit", "MixArmorKeyInput", "MixPaidArmorCommit" -> verifiedTomCompanion();
            case "MixMimicryTransition", "MixMimicryTimeline", "MixNativeShieldDisable" -> verifiedMore();
            case "MixPaidSpellActions" -> verifiedTomCompanion();
            case "MixPaidProjectileTick" -> verifiedTomCompanion();
            case "MixPrimaryWeaponHit" -> verifiedSwords() || verifiedTomCompanion();
            case "MixPlayerWeaponWear", "MixSwordOrdinaryWear", "MixGemWearContext",
                 "MixManualWeaponInput", "MixWeaponKeyInput", "MixWeaponActivation", "MixWeaponManaPayment", "MixNativeGemEffect", "MixReleasedWeapon", "MixReturnedWeaponPickup",
                 "MixNativeGemSummon", "MixNativeGemHealing", "MixPassiveGemEffect", "MixManualGemEffect", "MixGemMomentum" -> verifiedSwords();
            case "MixTideFishingRodItem", "MixTideCastLifecycle", "MixTideFishingHook", "MixTideBaitLifecycle", "MixTideBaitContents", "MixTideNormalWindow", "MixTideSpeciesRoll", "MixTideSpeciesWeight" -> verifiedTide();
            case "MixHandsOnCastGate" -> verifiedHandsOnFishing();
            case "MixHandsOnTackleEntity", "MixHandsOnCatch", "MixHandsOnCatchRoll", "MixHandsOnLanding" -> verifiedHandsOnTide();
            case "MixTargetFinder"           -> isModPresent("bettercombat");
            // Titan's Grip's off-hand reveal. Better Combat is the mod that hides the slot, so
            // the wrapper has a job whenever it is present; Spartan Weaponry hides nothing but is
            // the other mod that makes a weapon two-handed, and the perk registers for either, so
            // the hook has to exist on a Spartan-only install too — otherwise the reveal path and
            // the penalty-suppression path would disagree about who holds the exemption.
            case "MixPlayerOffhandSlot"      -> isModPresent("bettercombat") || isModPresent("spartanweaponry");
            case "MixTwoHandedWeaponTrait"   -> isModPresent("spartanweaponry");
            case "MixArsSpellPayment"        -> isModPresent("ars_nouveau");
            case "MixGunItem"                -> isModPresent("pointblank");
            case "MixTrueInvisibilityEffect", "MixAbstractMagicProjectile",
                 "MixCreeperHeadProjectile", "WallOfFireEntityAccess" -> isModPresent("irons_spellbooks");
            case "MixSalvagingMenu", "MixReforgingResultSlot",
                 "MixApothEnchantmentMenu" -> isModPresent("apotheosis");
            case "MixPathingStuckHandler"    -> isModPresent("minecolonies");
            // Apprentice's Codex's spell dispenser. Two conditions, not one: the mod has to be
            // there, and the operator has to want the integration. enableApprenticeCodexIntegration
            // is therefore a restart-required flag, for the same reason the Tinkers' one is — no
            // config toggle can hot-unload a mixin, and pretending otherwise is worse than saying so.
            case "MixSpellDispenserCastHelper" -> isModPresent("apprenticecodex") && codexEnabled();
            case "MixToolDamageUtil", "MixToolDamageUtil312",
                 "MixTinkerStationBlockEntity", "MixLazyResultContainer",
                 "MixToolHarvestLogic", "MixModifiableBowItem", "MixModifiableCrossbowItem",
                 "MixThrownTool", "MixThrowingModule", "MixMeltingModule",
                 "MixCastingBlockEntity"     -> applyTconstruct(simple);
            // Tinkers' add-on seams (S5). Same three conditions as above plus the add-on's own mod
            // id, because the target class belongs to the add-on — or, for MixToolAttackUtil, to
            // Tinkers' itself but exists only to serve add-on perks, so injecting it without the
            // add-on would be a hook with no reader.
            case "MixManaModifier", "MixArsNouveauBaseModifier",
                 "MixToolAttackUtil"         -> applyAddon(simple, "tcintegrations");
            case "MixToolLevellingUtil"      -> applyAddon(simple, "tinkerslevellingaddon");
            case "MixToolEnergyUtil"         -> applyAddon(simple, "etstlib");
            case "MixParCoolParkourability", "MixParCoolActionCapabilities",
                 "MixParCoolClientProxy", "MixParCoolSettingScreen" -> applyParCoolV4(simple);
            case "MixParCoolV3Parkourability", "MixParCoolV3ActionInfo",
                 "MixParCoolV3PlayerDamageHandler", "MixParCoolV3SyncActionState" -> applyParCoolV3(simple);
            default                          -> true;
        };
    }

    /**
     * Whether the Apprentice's Codex integration is switched on, read through the server-safe
     * config holder for the same reason {@link #tconstructEnabled()} is: this runs during class
     * transformation on both distributions and the YACL types are client-only. A configuration that
     * cannot be read at all leaves the integration on, which is the field's own default.
     */
    private static boolean codexEnabled() {
        try {
            return HandlerCommonConfig.HANDLER.instance().enableApprenticeCodexIntegration;
        } catch (RuntimeException | LinkageError e) {
            return true;
        }
    }

    /** The three conditions every Tinkers'-targeting mixin shares, with the verdict recorded. */
    private static boolean applyTconstruct(String simpleName) {
        if (!isModPresent(TConstructProfile.MOD_ID)) {
            TCONSTRUCT_DECISIONS.put(simpleName, "Tinker's Construct is not installed");
            return false;
        }
        TConstructProfile profile = tconstructProfile();
        if (!profile.allowsMixin(simpleName)) {
            TCONSTRUCT_DECISIONS.put(simpleName, refusal(profile, simpleName));
            return false;
        }
        if (!tconstructEnabled()) {
            TCONSTRUCT_DECISIONS.put(simpleName, "enableTConstructIntegration is off");
            return false;
        }
        TCONSTRUCT_DECISIONS.put(simpleName, APPLIED);
        return true;
    }

    /**
     * Why {@code profile} does not take {@code simpleName}, in the sentence the diagnostic shows.
     *
     * <p>Three different answers because they have three different fixes: an unrecognised build
     * injects nothing until somebody reads it; the 3.12 line injects the durability seams and the
     * operator reading the compat report should know that is the whole list; and the 3.11 line
     * refuses only the 3.12-shaped redirect, which is not a problem at all.
     */
    private static String refusal(TConstructProfile profile, String simpleName) {
        return switch (profile) {
            case UNKNOWN -> "the installed version resolved to profile UNKNOWN, which this release "
                    + "does not inject into";
            case BETA_312 -> "the installed version resolved to profile BETA_312, on which this "
                    + "release verified only the wear, station-take and result-container seams; "
                    + simpleName + " is not one of them";
            case STABLE_311 -> simpleName + " is the 3.12 shape of a seam that profile STABLE_311 "
                    + "reaches through its own mixin";
        };
    }

    /**
     * The add-on conditions: everything a Tinkers' mixin needs, plus the add-on's own mod id.
     *
     * <p>Recorded in the same map as the core decisions, so
     * {@code TConstructCompatibilityStatus} reports an add-on hook that did not apply in the same
     * sentence form as one that did.
     */
    private static boolean applyAddon(String simpleName, String addonModId) {
        if (!isModPresent(addonModId)) {
            TCONSTRUCT_DECISIONS.put(simpleName, addonModId + " is not installed");
            return false;
        }
        return applyTconstruct(simpleName);
    }

    private static boolean applyParCoolV4(String simpleName) {
        if (!isModPresent(com.otectus.runicskills.integration.ParCoolPresence.MOD_ID)) {
            com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(
                    simpleName, "parcool is not installed");
            return false;
        }
        var profile = com.otectus.runicskills.integration.ParCoolPresence.profile();
        if (profile != com.otectus.runicskills.integration.ParCoolPresence.Profile.V4_VERIFIED) {
            com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(
                    simpleName, profile == com.otectus.runicskills.integration.ParCoolPresence.Profile.V3_VERIFIED
                            ? "deferred to ParCool 3.4.3.3 profile"
                            : "ParCool 4.0.2.0 verified profile not matched ("
                                    + com.otectus.runicskills.integration.ParCoolPresence.verificationDetail() + ")");
            return false;
        }
        com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(simpleName, APPLIED);
        return true;
    }

    private static boolean applyParCoolV3(String simpleName) {
        if (!isModPresent(com.otectus.runicskills.integration.ParCoolPresence.MOD_ID)) {
            com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(
                    simpleName, "parcool is not installed");
            return false;
        }
        var profile = com.otectus.runicskills.integration.ParCoolPresence.profile();
        if (profile != com.otectus.runicskills.integration.ParCoolPresence.Profile.V3_VERIFIED) {
            com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(
                    simpleName, profile == com.otectus.runicskills.integration.ParCoolPresence.Profile.V4_VERIFIED
                            ? "deferred to ParCool 4.0.2.0 profile"
                            : "ParCool 3.4.3.3 verified profile not matched ("
                                    + com.otectus.runicskills.integration.ParCoolPresence.verificationDetail() + ")");
            return false;
        }
        com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinDecision(simpleName, APPLIED);
        return true;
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
        int dot = mixinClassName.lastIndexOf('.');
        String simple = dot >= 0 ? mixinClassName.substring(dot + 1) : mixinClassName;
        if (STACK_TRACKED_MIXINS.contains(simple)) {
            STACK_MIXIN_MERGED.add(simple);
        }
        if (mixinClassName.endsWith(".MixPaidSpellActions"))
            com.otectus.runicskills.integration.tom.TomHookVerification.record(mixinInfo.getClassNode(0), targetClass);
        if (mixinClassName.endsWith(".MixPrimaryWeaponHit") || mixinClassName.endsWith(".MixPaidProjectileTick")
                || mixinClassName.endsWith(".MixCounterspellCommit") || mixinClassName.endsWith(".MixArmorKeyInput") || mixinClassName.endsWith(".MixPaidArmorCommit"))
            com.otectus.runicskills.integration.tom.TomHookVerification.combat(mixinClassName,mixinInfo.getClassNode(0),targetClass);
        if (mixinClassName.contains(".mixin.simplyswords.") || mixinClassName.endsWith(".MixAnvilMenu")) {
            com.otectus.runicskills.integration.simplyswords.SwordsHookVerification.record(mixinClassName, mixinInfo.getClassNode(0), targetClass);
        }
        if (mixinClassName.contains(".mixin.tide.")) {
            com.otectus.runicskills.integration.tide.TideHookVerification.record(mixinClassName, mixinInfo.getClassNode(0), targetClass);
        }
        if (mixinClassName.contains(".mixin.tconstruct.")) {
            TConstructHookLedger.recordTarget(mixinClassName, mixinInfo.getClassNode(0), targetClass);
        }
        if (mixinClassName.contains(".mixin.parcool.")) {
            boolean verified = targetClass != null && targetClass.methods != null
                    && targetClass.methods.stream().anyMatch(m -> m.name != null && m.name.contains("runicskills$"));
            com.otectus.runicskills.integration.ParCoolCompatibilityStatus.recordMixinMerged(simple, verified);
        }
    }

    private static boolean verifiedTide() {
        if (!isModPresent("tide")) return false;
        var file = LoadingModList.get().getModFileById("tide");
        var module = com.otectus.runicskills.integration.common.IntegrationModule.TIDE;
        return file.getMods().stream().anyMatch(mod -> "tide".equals(mod.getModId()) && module.version.equals(mod.getVersion().toString()))
                && module.sha256.equals(com.otectus.runicskills.integration.common.IntegrationRuntime.sha256(file.getFile().getFilePath()));
    }
    private static boolean verifiedHandsOnFishing() {
        return isModPresent(com.otectus.runicskills.integration.HandsOnFishingPresence.MOD_ID)
                && com.otectus.runicskills.integration.HandsOnFishingPresence.isVerified();
    }
    private static boolean verifiedHandsOnTide() {
        return verifiedTide() && verifiedHandsOnFishing();
    }
    private static boolean verifiedTomCompanion() {
        if (!isModPresent("runicskills_tom_compat") || !isModPresent("traveloptics") || !isModPresent("irons_spellbooks")) return false;
        var list = LoadingModList.get();
        var irons = list.getModFileById("irons_spellbooks");
        var ironsHash = com.otectus.runicskills.integration.common.IntegrationRuntime.sha256(irons.getFile().getFilePath());
        return com.otectus.runicskills.integration.common.IntegrationModule.TOM.sha256.equals(
                com.otectus.runicskills.integration.common.IntegrationRuntime.sha256(list.getModFileById("traveloptics").getFile().getFilePath()))
                && irons.getMods().stream().anyMatch(mod -> "irons_spellbooks".equals(mod.getModId())
                && com.otectus.runicskills.integration.tom.TomIronsProfiles.supports(mod.getVersion().toString(), ironsHash));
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
