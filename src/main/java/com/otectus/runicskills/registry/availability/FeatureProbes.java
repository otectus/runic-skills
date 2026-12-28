package com.otectus.runicskills.registry.availability;

import com.otectus.runicskills.common.durability.DurabilityPerkRules;
import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.HandsOnFishingPresence;
import com.otectus.runicskills.integration.ParCoolPresence;
import com.otectus.runicskills.integration.common.IntegrationAvailability;
import com.otectus.runicskills.integration.common.RelicCare;
import com.otectus.runicskills.integration.common.WeaponCombat;
import com.otectus.runicskills.integration.simplyswords.SwordsInspection;
import com.otectus.runicskills.integration.simplyswords.SwordsWear;
import com.otectus.runicskills.integration.tconstruct.TConstructCompatibilityStatus;
import com.otectus.runicskills.integration.tconstruct.TConstructCompatibilityStatus.Capability;
import com.otectus.runicskills.integration.tide.TideBaitkeeper;
import com.otectus.runicskills.integration.tide.TideCatchBridge;
import com.otectus.runicskills.integration.tide.TideJournal;
import com.otectus.runicskills.integration.tide.TideManyWaters;
import com.otectus.runicskills.integration.tide.TideNormalWindow;
import com.otectus.runicskills.integration.tide.TidePowers;
import com.otectus.runicskills.integration.tide.TidePreparation;
import com.otectus.runicskills.integration.tom.TomAquaAttunement;
import com.otectus.runicskills.integration.tom.TomCastRewards;
import com.otectus.runicskills.integration.tom.TomTalent;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.availability.FeatureAvailability.Reason;
import com.otectus.runicskills.registry.powers.Power;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The answers behind {@link FeatureRule.Probe}: whether the exact seam a feature acts through is
 * there, once its integration is known to be usable.
 *
 * <p>Every answer comes from the class that owns the seam. This one only translates it into a
 * {@link FeatureAvailability}, so a feature's effect and its place in the menu cannot disagree.
 * None of the owners names a class of an optional mod.
 */
final class FeatureProbes {

    private static final FeatureAvailability NO_CAPABILITY = FeatureAvailability.unavailable(Reason.CAPABILITY_MISSING);
    private static final FeatureAvailability NOT_VERIFIED = FeatureAvailability.unavailable(Reason.UNSUPPORTED_VERSION);
    private static final FeatureAvailability NO_CONTENT = FeatureAvailability.unavailable(Reason.CONTENT_MISSING);
    private static final FeatureAvailability OWNED_ELSEWHERE =
            FeatureAvailability.unavailable(Reason.OWNED_BY_OTHER_MOD);

    private static final Map<String, Capability[]> CAPABILITIES = new ConcurrentHashMap<>();
    private static final Map<String, FeatureAvailability> ITEM_PREFIXES = new ConcurrentHashMap<>();
    @Nullable private static volatile Boolean runicItems;

    private FeatureProbes() {
    }

    /** What stops {@code rule}'s feature at the seam itself, or {@code null} when nothing does. */
    @Nullable
    static FeatureAvailability problem(FeatureRule rule) {
        FeatureAvailability problem = ask(rule);
        // Name the mod, so the message says where to look.
        if (problem == NO_CAPABILITY) return hookMissing(rule);
        return problem == NOT_VERIFIED ? rule.allOf().get(rule.allOf().size() - 1).unsupported() : problem;
    }

    /** {@link Reason#CAPABILITY_MISSING}, naming the mod the rule's own hook belongs to. */
    static FeatureAvailability hookMissing(@Nullable FeatureRule rule) {
        return rule == null || rule.allOf().isEmpty() ? NO_CAPABILITY
                : rule.allOf().get(rule.allOf().size() - 1).hookMissing();
    }

    @Nullable
    private static FeatureAvailability ask(FeatureRule rule) {
        return switch (rule.probe()) {
            case NONE -> null;
            case TCONSTRUCT -> tinkers(rule);
            case IMMERSIVE -> immersive(rule);
            case EVIDENCE -> evidence(rule);
            case PARCOOL_ACTION -> parcoolAction(rule);
            case PARCOOL_STAMINA -> ParCoolPresence.usesParCoolStamina() ? null : OWNED_ELSEWHERE;
            case RUNIC_ITEMS -> hasRunicItems() ? null : NO_CONTENT;
            case ITEM_PREFIX -> itemsNamed(rule.capability());
            case STACK_OWNERSHIP -> !HandlerCommonConfig.HANDLER.instance().enablePackMule
                    ? FeatureAvailability.CONFIG_DISABLED
                    : StackRepresentationProvider.decision().grantsPackMuleCapacity() ? null : OWNED_ELSEWHERE;
            case ENCHANTMENT_HIDING -> HandlerCommonConfig.HANDLER.instance().enableScholarEnchantmentHiding
                    ? null : FeatureAvailability.CONFIG_DISABLED;
        };
    }

    // -- Tinkers' ----------------------------------------------------------------------------

    @Nullable
    private static FeatureAvailability tinkers(FeatureRule rule) {
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        if (!(rule.kind() == FeatureKind.POWER ? config.enableTConstructPowers : config.enableTConstructPerks)) {
            return FeatureAvailability.CONFIG_DISABLED;
        }
        TConstructCompatibilityStatus status = TConstructCompatibilityStatus.current();
        // The hook may have applied on a Tinkers' line whose content nobody has verified against.
        if (!status.supports(Capability.NATIVE_CONTENT)) return NO_CAPABILITY;
        for (Capability capability : CAPABILITIES.computeIfAbsent(rule.capability(), FeatureProbes::parse)) {
            if (!status.supports(capability)) return NO_CAPABILITY;
        }
        return null;
    }

    private static Capability[] parse(String names) {
        return Arrays.stream(names.split(",")).map(Capability::valueOf).toArray(Capability[]::new);
    }

    // -- Immersive series --------------------------------------------------------------------

    @Nullable
    private static FeatureAvailability immersive(FeatureRule rule) {
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        return (rule.kind() == FeatureKind.POWER ? config.enableImmersivePowers : config.enableImmersivePerks)
                ? null : FeatureAvailability.CONFIG_DISABLED;
    }

    // -- ParCool ------------------------------------------------------------------------------

    @Nullable
    private static FeatureAvailability parcoolAction(FeatureRule rule) {
        if (rule.kind() == FeatureKind.PASSIVE) {
            return ParCoolPresence.isFastRunSpeedSupported() ? null : NO_CAPABILITY;
        }
        if (!HandlerCommonConfig.HANDLER.instance().enableParCoolActionGating) return FeatureAvailability.CONFIG_DISABLED;
        return ParCoolPresence.isActionPerkSupported(rule.id()) ? null : NO_CAPABILITY;
    }

    // -- Verified artifacts --------------------------------------------------------------------

    @Nullable
    private static FeatureAvailability evidence(FeatureRule rule) {
        return rule.kind() == FeatureKind.POWER ? evidencePower(rule.id()) : evidencePerk(rule.id());
    }

    @Nullable
    private static FeatureAvailability evidencePerk(String id) {
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        return switch (id) {
            case "tom_aqua_attunement" -> check(TomAquaAttunement.available(), TomAquaAttunement.percent());
            case "tom_measured_current" -> check(TomCastRewards.availability(false), config.tomMeasuredCurrentPercent);
            case "tom_changing_tides" -> check(TomCastRewards.availability(false), config.tomChangingTidesPercent);
            case "tom_bound_companion" -> check(TomCastRewards.availability(false), 1);
            case "tom_talent_composure" -> check(TomTalent.availability(), 1);
            case "tide_many_waters" -> check(TideManyWaters.available(), config.tideManyWatersPercent);
            case "tide_baitkeeper" -> check(TideBaitkeeper.available(), config.tideBaitkeeperPercent);
            case "tide_patient_hands" -> HandsOnFishingPresence.ownsRodDurability()
                    ? OWNED_ELSEWHERE : check(TideCatchBridge.available(), config.tidePatientHandsPercent);
            case "tide_careful_landing" -> HandsOnFishingPresence.ownsRodDurability()
                    ? OWNED_ELSEWHERE : check(TideCatchBridge.available(), config.tideCarefulLandingPercent);
            case "tide_measured_cast" -> check(TidePreparation.available(), config.tideMeasuredCastPercent);
            case "tide_sure_line" -> check(TideNormalWindow.availability(false), config.tideSureLineHundredths);
            case "tide_read_the_water", "tide_field_naturalist" -> check(TideJournal.availability(false, false), 1);
            case "ss_patient_temper" -> check(SwordsWear.available(), config.ssPatientTemperPercent);
            case "ss_resonant_reading" -> check(SwordsInspection.available(), 1);
            case "ss_relic_care" -> check(RelicCare.available(id), config.ssRelicCarePercent);
            case "sm_relic_care" -> check(RelicCare.available(id), config.smRelicCarePercent);
            case "ss_measured_steel" -> check(WeaponCombat.availability(id, false), config.ssMeasuredSteelPercent);
            case "sm_measured_blows" -> check(WeaponCombat.availability(id, false), config.smMeasuredBlowsPercent);
            case "sm_couched_discipline" -> check(WeaponCombat.availability(id, false), config.smCouchedDisciplinePercent);
            default -> check(WeaponCombat.availability(id, false), 1);
        };
    }

    @Nullable
    private static FeatureAvailability evidencePower(String id) {
        Power power = RegistryPowers.getPower(id);
        if (power == null) return NO_CAPABILITY;
        if (TidePowers.owns(power)) {
            if (com.otectus.runicskills.integration.tide.TideUnbrokenThread.ID.equals(id)
                    && HandsOnFishingPresence.ownsRodDurability()) {
                return OWNED_ELSEWHERE;
            }
            return check(TidePowers.availability(power), TidePowers.hasEffect(power) ? 1 : 0);
        }
        if (TomCastRewards.owns(power)) return check(TomCastRewards.availability(true), 1);
        return check(WeaponCombat.availability(id, true), 1);
    }

    @Nullable
    private static FeatureAvailability check(boolean available, double amount) {
        if (!available) return NO_CAPABILITY;
        return amount > 0 ? null : FeatureAvailability.CONFIG_DISABLED;
    }

    @Nullable
    private static FeatureAvailability check(IntegrationAvailability.Result result, double amount) {
        return switch (result.state()) {
            case AVAILABLE -> amount > 0 ? null : FeatureAvailability.CONFIG_DISABLED;
            case DISABLED, OBSERVE -> FeatureAvailability.CONFIG_DISABLED;
            case UNVERIFIED_VERSION, UNVERIFIED_ARTIFACT -> NOT_VERIFIED;
            case ABSENT, UNAVAILABLE -> NO_CAPABILITY;
        };
    }

    // -- Content --------------------------------------------------------------------------------

    /** Cached like {@link #hasRunicItems}, by prefix. */
    @Nullable
    private static FeatureAvailability itemsNamed(String prefix) {
        FeatureAvailability known = ITEM_PREFIXES.computeIfAbsent(prefix, wanted ->
                ForgeRegistries.ITEMS.getKeys().stream().anyMatch(id -> id.toString().startsWith(wanted))
                        ? FeatureAvailability.NATIVE
                        : FeatureAvailability.unavailable(Reason.CONTENT_MISSING, wanted + "*"));
        return known.usable() ? null : known;
    }

    /** Cached: the item registry is frozen before anything can ask. */
    private static boolean hasRunicItems() {
        Boolean known = runicItems;
        if (known == null) {
            boolean found = false;
            for (Item item : ForgeRegistries.ITEMS) {
                if (DurabilityPerkRules.isRunicItem(new ItemStack(item))) {
                    found = true;
                    break;
                }
            }
            runicItems = known = found;
        }
        return known;
    }
}
