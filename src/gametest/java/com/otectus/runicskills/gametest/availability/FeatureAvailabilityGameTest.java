package com.otectus.runicskills.gametest.availability;

import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.gametest.MockPlayers;
import com.otectus.runicskills.gametest.availability.AvailabilityFixtures.Withdrawn;
import com.otectus.runicskills.config.models.TitleModel;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.network.PacketRateLimiter;
import com.otectus.runicskills.network.packet.common.AdjustPassiveSP;
import com.otectus.runicskills.network.packet.common.PowerEquipSP;
import com.otectus.runicskills.network.packet.common.TogglePerkSP;
import com.otectus.runicskills.registry.RegistryAttributes;
import com.otectus.runicskills.registry.RegistryPassives;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.RegistryTitles;
import com.otectus.runicskills.registry.availability.Availability;
import com.otectus.runicskills.registry.availability.FeatureAvailability;
import com.otectus.runicskills.registry.availability.FeatureAvailability.Reason;
import com.otectus.runicskills.registry.availability.FeatureKind;
import com.otectus.runicskills.registry.availability.FeatureManifest;
import com.otectus.runicskills.registry.availability.FeatureReconciler;
import com.otectus.runicskills.registry.availability.FeatureRule;
import com.otectus.runicskills.registry.availability.Integration;
import com.otectus.runicskills.registry.availability.IntegrationHealth;
import com.otectus.runicskills.registry.passive.Passive;
import com.otectus.runicskills.registry.perks.Perk;
import com.otectus.runicskills.registry.powers.Power;
import com.otectus.runicskills.registry.powers.PowerEligibility;
import com.otectus.runicskills.registry.powers.PowerTier;
import com.otectus.runicskills.registry.title.Title;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static com.otectus.runicskills.gametest.availability.AvailabilityFixtures.check;
import static com.otectus.runicskills.gametest.availability.AvailabilityFixtures.mastered;
import static com.otectus.runicskills.gametest.availability.AvailabilityFixtures.usablePowers;

/**
 * One answer per feature, obeyed everywhere, and progress that survives the answer changing.
 *
 * <p>The class runs in every runtime profile, so nothing here assumes which mods are installed: the
 * expected answer is derived from the manifest and the mods that are actually there.
 */
@GameTestHolder("runicskills")
@PrefixGameTestTemplate(false)
public class FeatureAvailabilityGameTest {

    private static final String EMPTY = "empty";

    // -- The answer -------------------------------------------------------------------------------

    @GameTest(template = EMPTY)
    public static void aMissingIntegrationTakesItsFeaturesOrStartsTheirFallback(GameTestHelper helper) {
        int unavailable = 0;
        for (FeatureRule rule : FeatureManifest.all()) {
            boolean missing = rule.allOf().stream().anyMatch(i -> !i.installed())
                    || !rule.anyOf().isEmpty() && rule.anyOf().stream().noneMatch(Integration::installed);
            if (!missing) continue;
            FeatureAvailability answer = answer(rule);
            check(rule.fallback() ? answer.isFallback() : !answer.usable(),
                    rule.kind().id() + " " + rule.id() + " reads " + answer + " although its mod is missing");
            if (!answer.usable()) unavailable++;
        }
        // Whatever the profile, some integration is missing; zero would mean the loop checked nothing.
        check(unavailable > 0, "no rule was exercised");
        helper.succeed();
    }

    /** The tree, the effect, the equip path and the budget must not hold opinions of their own. */
    @GameTest(template = EMPTY)
    public static void everyConsumerFollowsTheSameAnswer(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "avail_consumers");
        SkillCapability capability = mastered(player);
        for (Perk perk : RegistryPerks.getCachedValues()) {
            if (Availability.of(perk).usable()) continue;
            capability.setPerkRank(perk, 1);
            check(!perk.isEnabled(player), perk.getName() + " takes effect although it is unavailable");
            check(perk.getPlayerRank(player) == 0, perk.getName() + " reports a rank although it is unavailable");
            check(RegistryPerks.countEnabledPerks(capability) == 0,
                    perk.getName() + " costs budget although it is unavailable");
            capability.setPerkRank(perk, 0);
        }
        for (Power power : RegistryPowers.getCachedValues()) {
            FeatureAvailability availability = Availability.of(power);
            if (availability.usable()) continue;
            check(!PowerEligibility.evaluateEquip(player, power).eligible(), power.getName() + " can be equipped although it is unavailable");
            capability.equipPower(power);
            check(!PowerEligibility.evaluateActive(player, power).eligible(), power.getName() + " is active although it is unavailable");
            check(PowerEligibility.spentPowerPoints(capability) == 0, power.getName() + " costs points although it is unavailable");
            capability.unequipPower(power);
        }
        for (Passive passive : RegistryPassives.getCachedValues()) {
            if (Availability.of(passive).usable()) continue;
            capability.passiveLevel.put(passive.getName(), 1);
            check(passive.getEffectiveLevel(player) == 0, passive.getName() + " takes effect although it is unavailable");
        }
        helper.succeed();
    }

    /** Installed is not enough: an integration that did not start is as good as missing. */
    @GameTest(template = EMPTY)
    public static void anIntegrationThatFailedToStartCountsAsUnusable(GameTestHelper helper) {
        for (Integration integration : Integration.values()) {
            if (!integration.usable() || integration.modIds().isEmpty()) continue;
            String modId = integration.modIds().get(0);
            IntegrationHealth.failed(modId, "simulated by a test");
            try {
                FeatureAvailability problem = integration.problem();
                check(problem != null && problem.reason() == Reason.INTEGRATION_FAILED, integration + " reads " + problem);
                for (FeatureRule rule : FeatureManifest.all()) {
                    if (!rule.allOf().contains(integration)) continue;
                    check(!answer(rule).isNative(), rule.id() + " is still native after " + integration + " failed");
                }
            } finally {
                IntegrationHealth.clearForTests(modId);
            }
            check(integration.usable(), integration + " did not recover");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void switchingAnIntegrationOffIsLive(GameTestHelper helper) throws ReflectiveOperationException {
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        for (Integration integration : Integration.values()) {
            if (!integration.usable() || integration.switchKey() == null) continue;
            var field = HandlerCommonConfig.class.getField(integration.switchKey());
            field.setBoolean(config, false);
            try {
                FeatureAvailability problem = integration.problem();
                check(problem != null && problem.reason() == Reason.INTEGRATION_DISABLED, integration + " reads " + problem);
            } finally {
                field.setBoolean(config, true);
            }
            check(integration.usable(), integration + " did not come back");
        }
        helper.succeed();
    }

    /** Another mod can take a feature away. It cannot give one back. */
    @GameTest(template = EMPTY)
    public static void aDeclaredConditionOnlyRestricts(GameTestHelper helper) {
        ResourceLocation id = RegistryPerks.SUMMONER.get().key;
        Availability.declare(FeatureKind.PERK, id, () -> FeatureAvailability.unavailable(Reason.CONTENT_MISSING, "example:item"));
        Availability.declare(FeatureKind.PERK, id, () -> FeatureAvailability.NATIVE);
        try {
            check(Availability.of(RegistryPerks.SUMMONER.get()).reason() == Reason.CONTENT_MISSING,
                    "a second declaration lifted the first");
        } finally {
            Availability.undeclareForTests(FeatureKind.PERK, id);
        }
        check(Availability.of(RegistryPerks.SUMMONER.get()).isNative(), "Summoner needs nothing");
        Perk withdrawn = RegistryPerks.getCachedValues().stream().filter(p -> !Availability.of(p).usable()).findFirst().orElseThrow();
        Availability.declare(FeatureKind.PERK, withdrawn.key, () -> FeatureAvailability.NATIVE);
        try {
            check(!Availability.of(withdrawn).usable(), "a declaration overrode the manifest");
        } finally {
            Availability.undeclareForTests(FeatureKind.PERK, withdrawn.key);
        }
        helper.succeed();
    }

    // -- Progress -----------------------------------------------------------------------------------

    @GameTest(template = EMPTY)
    public static void aPerkIsSuspendedAndRestoredOnceAndForFree(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "avail_perk");
        SkillCapability capability = mastered(player);
        Perk perk = RegistryPerks.SUMMONER.get();
        capability.setPerkRank(perk, 1);
        int experience = player.totalExperience;
        int skill = capability.getSkillLevel(perk.getSkill());
        try (Withdrawn ignored = new Withdrawn(FeatureKind.PERK, perk.key)) {
            // The effect stops with the answer; it does not wait for the bookkeeping.
            check(!perk.isEnabled(player), "a withdrawn perk still takes effect before the reconcile");
            FeatureReconciler.Report first = FeatureReconciler.refresh(player);
            check(first.suspended().size() == 1 && first.resumed().isEmpty(), "first pass: " + first);
            check(!FeatureReconciler.refresh(player).changed(), "a second pass changed something");
            check(capability.getPerkRank(perk) == 1 && !capability.isPerkActive(perk), "the rank was not kept as suspended");

            CompoundTag saved = capability.serializeNBT();
            SkillCapability reloaded = new SkillCapability();
            reloaded.deserializeNBT(saved);
            check(reloaded.getPerkRank(perk) == 1 && !reloaded.isPerkActive(perk), "a restart forgot the suspension");
            check(!FeatureReconciler.reconcile(reloaded).changed(), "a restart repeated the suspension");
        }
        check(!perk.isEnabled(player), "a perk returned without a reconcile, past the budget check");
        FeatureReconciler.Report back = FeatureReconciler.refresh(player);
        check(back.resumed().size() == 1 && perk.isEnabled(player), "the perk did not return: " + back);
        check(!FeatureReconciler.refresh(player).changed(), "restoring twice changed something");
        check(player.totalExperience == experience && capability.getSkillLevel(perk.getSkill()) == skill,
                "removing and restoring a mod paid the player");
        helper.succeed();
    }

    /** The suspended rank frees budget. Coming back must not take the player over it. */
    @GameTest(template = EMPTY)
    public static void aRestoredPerkWaitsForRoomInTheBudget(GameTestHelper helper) {
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        int cap = config.maxActivePerks;
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "avail_budget");
        SkillCapability capability = mastered(player);
        Perk suspended = RegistryPerks.SUMMONER.get();
        Perk replacement = RegistryPerks.ONE_HANDED.get();
        try {
            config.maxActivePerks = 1;
            capability.setPerkRank(suspended, 1);
            try (Withdrawn ignored = new Withdrawn(FeatureKind.PERK, suspended.key)) {
                FeatureReconciler.refresh(player);
                toggle(player, replacement, 1);
                check(capability.isPerkActive(replacement), "the freed budget could not be used");
            }
            check(!FeatureReconciler.refresh(player).changed(), "a perk returned into a full budget");
            toggle(player, suspended, 1);
            check(!capability.isPerkActive(suspended), "a packet resumed a perk past the budget");
            toggle(player, replacement, 0);
            toggle(player, suspended, 1);
            check(capability.isPerkActive(suspended) && RegistryPerks.countEnabledPerks(capability) == 1,
                    "selecting the suspended perk with room did not resume it");
        } finally {
            config.maxActivePerks = cap;
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void aSuspendedPowerFreesItsSlotAndWaitsForIt(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "avail_power");
        SkillCapability capability = mastered(player);
        List<Power> marks = usablePowers(PowerTier.MARK, null);
        for (int i = 0; i < PowerTier.MARK.maxEquipped; i++) capability.equipPower(marks.get(i));
        Power withdrawn = marks.get(0);
        Power replacement = marks.get(PowerTier.MARK.maxEquipped);
        int points = PowerEligibility.spentPowerPoints(capability);
        try (Withdrawn ignored = new Withdrawn(FeatureKind.POWER, withdrawn.key)) {
            FeatureReconciler.refresh(player);
            check(capability.isPowerSuspended(withdrawn) && !capability.isPowerEquipped(withdrawn), "the slot was not freed");
            check(PowerEligibility.spentPowerPoints(capability) == points - PowerTier.MARK.pointCost, "the points were not freed");
            CompoundTag saved = capability.serializeNBT();
            capability.deserializeNBT(saved);
            check(capability.isPowerSuspended(withdrawn), "a restart forgot the suspended Power");
            capability.equipPower(replacement);
        }
        check(!FeatureReconciler.refresh(player).changed(), "a Power returned to a full tier");
        capability.unequipPower(replacement);
        check(FeatureReconciler.refresh(player).resumed().size() == 1 && capability.isPowerEquipped(withdrawn)
                && !capability.isPowerSuspended(withdrawn), "the Power did not return to its free slot");
        check(PowerEligibility.spentPowerPoints(capability) == points, "points were duplicated or lost");
        helper.succeed();
    }

    /** Freed points buy other Powers; the old one must then not come back on top of them. */
    @GameTest(template = EMPTY)
    public static void aRestoredPowerWaitsForPowerPoints(GameTestHelper helper) {
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        int budget = config.powerPointBudgetMax;
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "avail_points");
        SkillCapability capability = mastered(player);
        List<Power> marks = usablePowers(PowerTier.MARK, null);
        try {
            config.powerPointBudgetMax = PowerTier.MARK.pointCost;
            capability.equipPower(marks.get(0));
            try (Withdrawn ignored = new Withdrawn(FeatureKind.POWER, marks.get(0).key)) {
                FeatureReconciler.refresh(player);
                capability.equipPower(marks.get(1));
            }
            check(!FeatureReconciler.refresh(player).changed(), "a Power returned without points to pay for it");
            check(PowerEligibility.spentPowerPoints(capability) <= PowerTier.MARK.pointCost, "over budget");
        } finally {
            config.powerPointBudgetMax = budget;
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void aWithdrawnPassiveLeavesNoModifierAndKeepsItsPoints(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "avail_passive");
        SkillCapability capability = mastered(player);
        Passive passive = RegistryPassives.MAX_HEALTH.get();
        capability.passiveLevel.put(passive.getName(), 2);
        RegistryAttributes.modifierAttributes(player);
        AttributeInstance health = player.getAttribute(passive.attribute);
        UUID id = UUID.fromString(passive.attributeUuid);
        double granted = health.getModifier(id).getAmount();
        try (Withdrawn ignored = new Withdrawn(FeatureKind.PASSIVE, passive.key)) {
            FeatureReconciler.refresh(player);
            check(health.getModifier(id) == null || health.getModifier(id).getAmount() == 0, "the modifier outlived the passive");
            check(capability.getPassiveLevel(passive) == 2, "the points were taken");
            dispatch(player, new AdjustPassiveSP(passive, 1)::handle);
            check(capability.getPassiveLevel(passive) == 2, "an unavailable passive could be raised");
            dispatch(player, new AdjustPassiveSP(passive, -1)::handle);
            check(capability.getPassiveLevel(passive) == 1, "points in an unavailable passive could not be taken back");
            capability.passiveLevel.put(passive.getName(), 2);
        }
        FeatureReconciler.refresh(player);
        check(health.getModifier(id) != null && health.getModifier(id).getAmount() == granted, "the passive did not return unchanged");
        helper.succeed();
    }

    // -- Requests ------------------------------------------------------------------------------------

    /** A modified client can ask for anything; the menu being empty is not the protection. */
    @GameTest(template = EMPTY)
    public static void packetsCannotUnlockWhatIsUnavailable(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "avail_packets");
        SkillCapability capability = mastered(player);
        int experience = player.totalExperience;
        for (FeatureRule rule : FeatureManifest.all()) {
            if (answer(rule).usable()) continue;
            switch (rule.kind()) {
                case PERK -> {
                    Perk perk = RegistryPerks.getPerk(rule.id());
                    toggle(player, perk, 1);
                    check(capability.getPerkRank(perk) == 0, "a packet unlocked " + rule.id());
                }
                case PASSIVE -> {
                    Passive passive = RegistryPassives.getPassive(rule.id());
                    dispatch(player, new AdjustPassiveSP(passive, 1)::handle);
                    check(capability.getPassiveLevel(passive) == 0, "a packet raised " + rule.id());
                }
                case POWER -> {
                    Power power = RegistryPowers.getPower(rule.id());
                    dispatch(player, new PowerEquipSP(power, true)::handle);
                    check(!capability.isPowerEquipped(power), "a packet equipped " + rule.id());
                }
                case TITLE -> throw new IllegalStateException("titles have no rules");
            }
        }
        check(capability.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) == 0, "a refused perk started the swap cooldown");
        check(player.totalExperience == experience, "a refused request cost experience");
        helper.succeed();
    }

    // -- Prerequisites ---------------------------------------------------------------------------------

    /**
     * A Crown asks for a Seal of its school. With every Seal gone the Mark takes over that role; it
     * must neither become impossible nor become free.
     */
    @GameTest(template = EMPTY)
    public static void aMissingTierDoesNotBlockOrOpenTheChain(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "avail_chain");
        SkillCapability capability = mastered(player);
        Power crown = usablePowers(PowerTier.CROWN, null).stream()
                .filter(c -> !usablePowers(PowerTier.SEAL, c.getSchoolId()).isEmpty()
                        && !usablePowers(PowerTier.MARK, c.getSchoolId()).isEmpty()).findFirst().orElseThrow();
        ResourceLocation[] seals = usablePowers(PowerTier.SEAL, crown.getSchoolId()).stream().map(p -> p.key).toArray(ResourceLocation[]::new);
        ResourceLocation[] marks = usablePowers(PowerTier.MARK, crown.getSchoolId()).stream().map(p -> p.key).toArray(ResourceLocation[]::new);
        Power mark = usablePowers(PowerTier.MARK, crown.getSchoolId()).get(0);

        capability.equipPower(mark);
        check(refusedForPrerequisite(player, crown), "a Mark alone opened the Crown while Seals exist");
        try (Withdrawn noSeals = new Withdrawn(FeatureKind.POWER, seals)) {
            check(PowerEligibility.evaluateEquip(player, crown).eligible(), "the Crown is unreachable without Seals: "
                    + PowerEligibility.evaluateEquip(player, crown).reason());
            capability.unequipPower(mark);
            check(refusedForPrerequisite(player, crown), "without Seals the Crown needs nothing at all, although Marks exist");
            try (Withdrawn noMarks = new Withdrawn(FeatureKind.POWER, marks)) {
                check(PowerEligibility.evaluateEquip(player, crown).eligible(), "the Crown asks for a Power nobody can have");
            }
        }
        helper.succeed();
    }

    // -- Titles ----------------------------------------------------------------------------------------

    /** A title that waits for something this server does not have is withdrawn, and only that one. */
    @GameTest(template = EMPTY)
    public static void titlesNeedTheContentTheyName(GameTestHelper helper) {
        for (String condition : List.of("EntityKilled/no_such_mod:boss/greater_or_equal/1", "EntityKilledBy/no_such_mod:boss/greater_or_equal/1",
                "ItemCrafted/no_such_mod:thing/greater_or_equal/1", "BlockMined/no_such_mod:ore/greater_or_equal/1",
                "Stat/no_such_mod:stat/greater_or_equal/1", "Advancement/no_such_mod:story/root/equals/true",
                "Special/dimension/equals/no_such_mod:moon")) {
            FeatureAvailability problem = new TitleModel("test", List.of("Skill/Magic/greater_or_equal/1", condition), false).problem();
            check(problem != null && problem.reason() == Reason.CONTENT_MISSING, condition + " was not reported as impossible: " + problem);
            check(problem.args().get(0).startsWith("no_such_mod:"), "the reason does not name the content: " + problem.args());
            check(new TitleModel("test", List.of(condition), true).problem() == null, "a title given to everyone needs nothing");
        }
        for (String condition : List.of("EntityKilled/ender_dragon/greater_or_equal/1", "ItemUsed/minecraft:bow/greater_or_equal/1",
                "BlockMined/minecraft:stone/greater_or_equal/1", "Stat/mob_kills/greater_or_equal/1",
                "Advancement/minecraft:story/mine_stone/equals/true", "Advancement/story-mine_stone/equals/true",
                "Special/dimension/equals/minecraft:the_nether", "GlobalLevel/any/greater_or_equal/1")) {
            check(new TitleModel("test", List.of(condition), false).problem() == null, condition + " can be met here");
        }
        helper.succeed();
    }

    /** The scan must not award a withdrawn title, and must not take back one that was earned. */
    @GameTest(template = EMPTY)
    public static void aWithdrawnTitleCannotBeEarnedButIsNotTakenBack(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "avail_titles");
        SkillCapability capability = SkillCapability.get(player);
        Title title = RegistryTitles.getTitle("fighter");
        check(Availability.of(title).isNative(), "Fighter needs only a skill level");
        try (Withdrawn ignored = new Withdrawn(FeatureKind.TITLE, title.key())) {
            capability.setUnlockTitle(title, false);
            mastered(player);
            RegistryTitles.syncTitles(player);
            check(!capability.getLockTitle(title), "the scan awarded a withdrawn title");
            capability.setUnlockTitle(title, true);
            RegistryTitles.syncTitles(player);
            check(capability.getLockTitle(title), "an earned title was taken back");
            check(Availability.notNative().stream().anyMatch(e -> e.key().kind() == FeatureKind.TITLE && e.key().id().equals(title.key())),
                    "the client is not told about the title");
        }
        capability.setUnlockTitle(title, false);
        RegistryTitles.syncTitles(player);
        check(capability.getLockTitle(title), "the title cannot be earned once it is available again");
        helper.succeed();
    }

    // -- Helpers ---------------------------------------------------------------------------------------

    private static boolean refusedForPrerequisite(ServerPlayer player, Power power) {
        return PowerEligibility.evaluateEquip(player, power).reason() == PowerEligibility.Reason.MISSING_PREREQUISITE;
    }

    private static FeatureAvailability answer(FeatureRule rule) {
        return switch (rule.kind()) {
            case PERK -> Availability.of(RegistryPerks.getPerk(rule.id()));
            case PASSIVE -> Availability.of(RegistryPassives.getPassive(rule.id()));
            case POWER -> Availability.of(RegistryPowers.getPower(rule.id()));
            case TITLE -> Availability.of(RegistryTitles.getTitle(rule.id()));
        };
    }

    private static void toggle(ServerPlayer player, Perk perk, int rank) {
        dispatch(player, new TogglePerkSP(perk, rank)::handle);
    }

    /** Runs a packet's real handler for {@code player}, as if it had just arrived. */
    private static void dispatch(ServerPlayer player, Consumer<Supplier<NetworkEvent.Context>> handler) {
        PacketRateLimiter.clearPlayer(player.getUUID());
        player.connection.connection.setListener(player.connection);
        try {
            var constructor = NetworkEvent.Context.class.getDeclaredConstructor(Connection.class, NetworkDirection.class, int.class);
            constructor.setAccessible(true);
            NetworkEvent.Context context = constructor.newInstance(player.connection.connection, NetworkDirection.PLAY_TO_SERVER, 0);
            handler.accept(() -> context);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
