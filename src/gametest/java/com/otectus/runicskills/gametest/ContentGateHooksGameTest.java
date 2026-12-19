package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.network.packet.common.TogglePerkSP;
import com.otectus.runicskills.registry.ContentGateHooks;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.perks.Perk;
import com.otectus.runicskills.registry.powers.Power;
import com.otectus.runicskills.registry.powers.PowerDispatch;
import com.otectus.runicskills.registry.powers.PowerEligibility;
import com.otectus.runicskills.registry.powers.PowerTier;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.BiPredicate;

/**
 * The availability predicates a class layer installs (2.4.0): a restricted perk is neither in effect
 * nor toggleable, a restricted Power reports {@code CLASS_RESTRICTED} at equip and at every proc, and
 * proc presentation resolves addon-namespaced Powers.
 *
 * <p>Predicates are scoped to the test's own player and restored in a {@code finally}.
 */
@GameTestHolder(RunicSkills.MOD_ID)
@PrefixGameTestTemplate(false)
public class ContentGateHooksGameTest {

    private static final String EMPTY = "empty";

    /** A single-rank perk this server leaves enabled and reachable below the cap. */
    private static Perk ordinaryPerk() {
        int cap = HandlerCommonConfig.HANDLER.instance().skillMaxLevel;
        for (Perk perk : RegistryPerks.getCachedValues()) {
            if (RunicSkills.MOD_ID.equals(perk.getMod()) && perk.getMaxRank() == 1
                    && perk.requiredLevel >= 1 && perk.requiredLevel <= cap
                    && !RegistryPerks.isDisabled(perk)) {
                return perk;
            }
        }
        throw new GameTestAssertException("no ordinary single-rank perk is registered");
    }

    private static SkillCapability capabilityOf(ServerPlayer player) {
        SkillCapability capability = SkillCapability.get(player);
        if (capability == null) throw new GameTestAssertException("player has no skill capability");
        return capability;
    }

    private static NetworkEvent.Context contextFor(ServerPlayer player) throws ReflectiveOperationException {
        player.connection.connection.setListener(player.connection);
        var constructor = NetworkEvent.Context.class.getDeclaredConstructor(
                net.minecraft.network.Connection.class, NetworkDirection.class, int.class);
        constructor.setAccessible(true);
        return constructor.newInstance(player.connection.connection, NetworkDirection.PLAY_TO_SERVER, 0);
    }

    @GameTest(template = EMPTY)
    public static void restrictedPerkIsNeitherInEffectNorToggleable(GameTestHelper helper) throws Exception {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "gate_perk");
        SkillCapability capability = capabilityOf(player);
        Perk perk = ordinaryPerk();
        capability.setSkillLevel(perk.getSkill(), perk.requiredLevel);
        capability.setPerkRank(perk, 1);
        if (!perk.isEnabled(player)) {
            throw new GameTestAssertException("baseline: " + perk.getName() + " should be in effect");
        }

        BiPredicate<Player, Perk> previous = ContentGateHooks.perkAvailable;
        UUID owner = player.getUUID();
        ContentGateHooks.perkAvailable = (p, candidate) ->
                !(p.getUUID().equals(owner) && candidate == perk) && previous.test(p, candidate);
        try {
            if (perk.isEnabled(player) || perk.getToggle(player) || perk.canPerk(player)) {
                throw new GameTestAssertException("a restricted perk still reports itself usable");
            }

            NetworkEvent.Context context = contextFor(player);
            // Disabling is always allowed, so a stale rank can be cleared.
            new TogglePerkSP(perk, 0).handle(() -> context);
            if (capability.getPerkRank(perk) != 0) {
                throw new GameTestAssertException("disabling a restricted perk was refused");
            }
        } finally {
            ContentGateHooks.perkAvailable = previous;
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void restrictedPerkEnableRequestIsRefused(GameTestHelper helper) throws Exception {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "gate_perk_toggle");
        SkillCapability capability = capabilityOf(player);
        Perk perk = ordinaryPerk();
        capability.setSkillLevel(perk.getSkill(), perk.requiredLevel);
        capability.setPerkRank(perk, 0);

        BiPredicate<Player, Perk> previous = ContentGateHooks.perkAvailable;
        UUID owner = player.getUUID();
        ContentGateHooks.perkAvailable = (p, candidate) ->
                !(p.getUUID().equals(owner) && candidate == perk) && previous.test(p, candidate);
        try {
            NetworkEvent.Context context = contextFor(player);
            new TogglePerkSP(perk, 1).handle(() -> context);
            if (capability.getPerkRank(perk) != 0) {
                throw new GameTestAssertException("the toggle packet enabled a restricted perk");
            }
        } finally {
            ContentGateHooks.perkAvailable = previous;
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void restrictedPowerIsDeniedAtEquipAndAtProc(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "gate_power");
        SkillCapability capability = capabilityOf(player);
        Power mark = RegistryPowers.TRUESHOT.get();
        capability.setSkillLevel(mark.getGoverningSkill(), PowerEligibility.governingSkillRequirement(PowerTier.MARK));
        if (!PowerEligibility.evaluateEquip(player, mark).eligible()) {
            throw new GameTestAssertException("baseline: trueshot should be equippable, got "
                    + PowerEligibility.evaluateEquip(player, mark).reason());
        }
        capability.equipPower(mark);

        BiPredicate<Player, Power> previous = ContentGateHooks.powerAvailable;
        UUID owner = player.getUUID();
        ContentGateHooks.powerAvailable = (p, candidate) ->
                !(p.getUUID().equals(owner) && candidate == mark) && previous.test(p, candidate);
        try {
            PowerEligibility.Reason active = PowerEligibility.evaluateActive(player, mark).reason();
            if (active != PowerEligibility.Reason.CLASS_RESTRICTED) {
                throw new GameTestAssertException("expected CLASS_RESTRICTED at proc, got " + active);
            }
            if (PowerDispatch.isEquipped(player, RegistryPowers.TRUESHOT)) {
                throw new GameTestAssertException("a restricted Power still fires from its slot");
            }
            capability.unequipPower(mark);
            PowerEligibility.Reason equip = PowerEligibility.evaluateEquip(player, mark).reason();
            if (equip != PowerEligibility.Reason.CLASS_RESTRICTED) {
                throw new GameTestAssertException("expected CLASS_RESTRICTED at equip, got " + equip);
            }
        } finally {
            ContentGateHooks.powerAvailable = previous;
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void byIdResolvesByFullKeyInAnyNamespace(GameTestHelper helper) {
        Power mark = RegistryPowers.TRUESHOT.get();
        if (RegistryPowers.byId(mark.key) != mark) {
            throw new GameTestAssertException("byId did not resolve a registered Power by its key");
        }
        if (RegistryPowers.byId(new ResourceLocation("someaddon", mark.getName())) != null) {
            throw new GameTestAssertException("byId resolved a path under the wrong namespace");
        }
        helper.succeed();
    }
}
