package com.otectus.runicskills.gametest.parcool;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.event.PerkToggleEvent;
import com.otectus.runicskills.gametest.MockPlayers;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ParCoolCompatibilityStatus;
import com.otectus.runicskills.integration.ParCoolPresence;
import com.otectus.runicskills.integration.ParCoolSkillTreeModel;
import com.otectus.runicskills.integration.lock.LockProviderRegistry;
import com.otectus.runicskills.integration.parcool.ParCoolV3ActionBridge;
import com.otectus.runicskills.registry.RegistryAttributes;
import com.otectus.runicskills.registry.RegistryPassives;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistrySkills;
import com.otectus.runicskills.registry.passive.Passive;
import com.otectus.runicskills.registry.perks.Perk;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Live NeoForge GameTests for ParCool 3.4.3.3-NF ({@code -PparcoolV3Profile=true}).
 *
 * <p>Uses reflection against ParCool 3.4.3.3-NF's runtime classes because {@code gametestClasses}
 * compiles against the ParCool 4.0.2.0 pin while the v3 runtime profile runs against the real
 * {@code ParCool-1.21.1-3.4.3.3-NF.jar}.
 */
@PrefixGameTestTemplate(false)
public class ParCoolV3IntegrationGameTest {

    private static final String EMPTY = "empty";

    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void v3ProfileSelectsAndMergesV3HooksOnly(GameTestHelper helper) {
        if (ParCoolPresence.profile() != ParCoolPresence.Profile.V3_VERIFIED) {
            throw new GameTestAssertException("Expected V3_VERIFIED profile, got " + ParCoolPresence.profile()
                    + " (" + ParCoolPresence.verificationDetail() + ")");
        }
        if (ParCoolCompatibilityStatus.state() != ParCoolCompatibilityStatus.State.V3_VERIFIED) {
            throw new GameTestAssertException("Expected status V3_VERIFIED, got " + ParCoolCompatibilityStatus.describe());
        }
        try {
            ClassLoader cl = ParCoolV3IntegrationGameTest.class.getClassLoader();
            Class.forName("com.alrex.parcool.common.attachment.common.Parkourability", false, cl);
            Class.forName("com.alrex.parcool.common.info.ActionInfo", false, cl);
            Class.forName("com.alrex.parcool.common.handlers.PlayerDamageHandler", false, cl);
            Class.forName("com.alrex.parcool.common.network.payload.ActionStatePayload", false, cl);
        } catch (ClassNotFoundException e) {
            throw new GameTestAssertException("Missing ParCool 3.4.3.3-NF class: " + e.getMessage());
        }
        for (String v3Mixin : ParCoolCompatibilityStatus.V3_MIXINS) {
            if (!ParCoolCompatibilityStatus.isMixinVerifiedMerged(v3Mixin)) {
                throw new GameTestAssertException("Expected v3 mixin " + v3Mixin + " to be verified merged: "
                        + ParCoolCompatibilityStatus.describe());
            }
        }
        for (String v4Mixin : ParCoolCompatibilityStatus.V4_MIXINS) {
            if (ParCoolCompatibilityStatus.isMixinVerifiedMerged(v4Mixin)) {
                throw new GameTestAssertException("v4 mixin " + v4Mixin + " must NOT merge on ParCool 3.4.3.3-NF");
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void v3ActionsGatedByActionInfoAndUngatedRemainAllowed(GameTestHelper helper) throws Exception {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "parcool_v3_actions");
        Object pk = getParkourability(player);
        Object actionInfo = pk.getClass().getMethod("getActionInfo").invoke(pk);
        Method canMethod = actionInfo.getClass().getMethod("can", Class.class);

        // Before ParCool settings sync (UNSYNCED_INSTANCE), native ActionInfo denies all moves;
        // Runic must never grant an action that native ParCool denies.
        Class<?> quickTurnCls = Class.forName("com.alrex.parcool.common.action.impl.QuickTurn");
        if ((Boolean) canMethod.invoke(actionInfo, quickTurnCls)) {
            throw new GameTestAssertException("Runic must not grant actions when native ActionInfo is unsynced/denied");
        }

        primeSyncedActionInfo(actionInfo);

        for (String simpleName : ParCoolSkillTreeModel.V3_ACTION_CLASS_TO_PERK_ID.keySet()) {
            Class<?> actionCls = Class.forName("com.alrex.parcool.common.action.impl." + simpleName);
            boolean allowed = (Boolean) canMethod.invoke(actionInfo, actionCls);
            if (allowed) {
                throw new GameTestAssertException("Fresh player should NOT be allowed v3 action " + simpleName);
            }
        }

        for (String ungated : ParCoolSkillTreeModel.V3_UNGATED_ACTION_CLASSES) {
            Class<?> actionCls = Class.forName("com.alrex.parcool.common.action.impl." + ungated);
            boolean allowed = (Boolean) canMethod.invoke(actionInfo, actionCls);
            if (!allowed) {
                throw new GameTestAssertException("Non-tree v3 action " + ungated + " must remain allowed");
            }
        }

        // Unlocking parcool_hang_on + parcool_hang_down unlocks both HangDown and JumpFromBar
        SkillCapability cap = SkillCapability.get(player);
        cap.setSkillLevel(RegistrySkills.ENDURANCE.get(), 32);
        cap.setPerkRank(RegistryPerks.PARCOOL_HANG_ON.get(), 1);
        cap.setPerkRank(RegistryPerks.PARCOOL_HANG_DOWN.get(), 1);

        Class<?> hangDownCls = Class.forName("com.alrex.parcool.common.action.impl.HangDown");
        Class<?> jumpFromBarCls = Class.forName("com.alrex.parcool.common.action.impl.JumpFromBar");
        if (!(Boolean) canMethod.invoke(actionInfo, hangDownCls)
                || !(Boolean) canMethod.invoke(actionInfo, jumpFromBarCls)) {
            throw new GameTestAssertException("Unlocking parcool_hang_down should unlock HangDown and JumpFromBar");
        }

        // Cascading disable on parent parcool_hang_on clears parcool_hang_down
        cap.setPerkRank(RegistryPerks.PARCOOL_HANG_ON.get(), 0);
        NeoForge.EVENT_BUS.post(new PerkToggleEvent.Post(
                player, RegistryPerks.PARCOOL_HANG_ON.get(), 1, 0, true, false));
        if (cap.getPerkRank(RegistryPerks.PARCOOL_HANG_DOWN.get()) != 0
                || (Boolean) canMethod.invoke(actionInfo, hangDownCls)) {
            throw new GameTestAssertException("Disabling parcool_hang_on should cascade and lock HangDown");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void v3ServerBlocksSpoofedDodgeIFramesAndActionStatePayloads(GameTestHelper helper) throws Exception {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "parcool_v3_server_gate");
        Object pk = getParkourability(player);
        Object actionInfo = pk.getClass().getMethod("getActionInfo").invoke(pk);
        primeSyncedActionInfo(actionInfo);

        Field doingField = Class.forName("com.alrex.parcool.common.action.Action").getDeclaredField("doing");
        doingField.setAccessible(true);

        Class<?> dodgeCls = Class.forName("com.alrex.parcool.common.action.impl.Dodge");
        Object dodgeAction = pk.getClass().getMethod("get", Class.class).invoke(pk, dodgeCls);

        // Simulate a modified client forcing Dodge.doing=true on the server without unlocking parcool_dodge
        doingField.setBoolean(dodgeAction, true);
        LivingIncomingDamageEvent spoofedAttack = new LivingIncomingDamageEvent(
                player, new DamageContainer(player.damageSources().generic(), 4.0F));
        Class<?> dmgHandler = Class.forName("com.alrex.parcool.common.handlers.PlayerDamageHandler");
        dmgHandler.getMethod("onAttack", LivingIncomingDamageEvent.class).invoke(null, spoofedAttack);
        if (spoofedAttack.isCanceled()) {
            throw new GameTestAssertException("Server granted Dodge i-frames to a player without parcool_dodge");
        }
        doingField.setBoolean(dodgeAction, false);

        // Verify ActionStatePayload filter drops unauthorized Start while keeping Finish
        Class<?> entryCls = Class.forName("com.alrex.parcool.common.network.payload.ActionStatePayload$Entry");
        Class<? extends Enum> typeCls = (Class<? extends Enum>) Class.forName(
                "com.alrex.parcool.common.network.payload.ActionStatePayload$Entry$Type");
        Object startEnum = Enum.valueOf(typeCls, "Start");
        Object finishEnum = Enum.valueOf(typeCls, "Finish");
        Constructor<?> entryCtor = entryCls.getConstructor(Class.class, typeCls, byte[].class);

        Object startEntry = entryCtor.newInstance(dodgeCls, startEnum, new byte[0]);
        Object finishEntry = entryCtor.newInstance(dodgeCls, finishEnum, new byte[0]);

        List<Object> filteredStart = ParCoolV3ActionBridge.filterNeoForgeServerStates(player, List.of(startEntry));
        if (!filteredStart.isEmpty()) {
            throw new GameTestAssertException("Unauthorized Start payload entry must be stripped");
        }

        List<Object> filteredMixed = ParCoolV3ActionBridge.filterNeoForgeServerStates(
                player, List.of(startEntry, finishEntry));
        if (filteredMixed.size() != 1 || filteredMixed.getFirst() != finishEntry) {
            throw new GameTestAssertException("Finish payload entry must be preserved while Start is stripped");
        }

        // Once parcool_dodge is unlocked, Start entries pass untouched
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        boolean prevPrereq = cfg.parcoolEnforceSkillTreePrerequisites;
        try {
            cfg.parcoolEnforceSkillTreePrerequisites = false;
            SkillCapability cap = SkillCapability.get(player);
            cap.setSkillLevel(RegistrySkills.DEXTERITY.get(), 32);
            cap.setPerkRank(RegistryPerks.PARCOOL_DODGE.get(), 1);
            List<Object> allowedStart = ParCoolV3ActionBridge.filterNeoForgeServerStates(player, List.of(startEntry));
            if (allowedStart.size() != 1 || allowedStart.getFirst() != startEntry) {
                throw new GameTestAssertException("Authorized Start payload entry must be preserved");
            }
        } finally {
            cfg.parcoolEnforceSkillTreePrerequisites = prevPrereq;
        }

        helper.succeed();
    }

    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void v3StaminaPassivesWorkAndV4MigrationPreservesDormantEntries(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        boolean prevCount = cfg.parcoolPerksCountTowardBudget;
        try {
            ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "parcool_v3_migration");
            SkillCapability cap = SkillCapability.get(player);
            cap.setSkillLevel(RegistrySkills.ENDURANCE.get(), 32);
            cap.setSkillLevel(RegistrySkills.CONSTITUTION.get(), 32);
            cap.setSkillLevel(RegistrySkills.DEXTERITY.get(), 32);

            if (com.otectus.runicskills.registry.availability.Availability.of(RegistryPassives.PARCOOL_FAST_RUN_SPEED.get()).usable()) {
                throw new GameTestAssertException("parcool_fast_run_speed must be unavailable on ParCool 3.4.3.3-NF");
            }
            Perk castaway = RegistryPerks.PARCOOL_CASTAWAY.get();
            if (!RegistryPerks.isDisabled(castaway)) {
                throw new GameTestAssertException("parcool_castaway must report disabled/dormant on ParCool 3.4.3.3-NF");
            }

            // Simulate loading a ParCool 4.0.2.0 save carrying parcool_castaway=1 and parcool_fast_run_speed=3
            CompoundTag v4Save = cap.serializeNBT();
            v4Save.putInt("perk.parcool_castaway", 1);
            v4Save.putInt("passive.parcool_fast_run_speed", 3);
            cap.deserializeNBT(v4Save);

            cfg.parcoolPerksCountTowardBudget = true;
            if (RegistryPerks.countEnabledPerks(cap) != 0) {
                throw new GameTestAssertException("Dormant parcool_castaway rank must NOT consume perk budget on 3.4.3.3-NF");
            }

            CompoundTag reSaved = cap.serializeNBT();
            if (reSaved.getInt("perk.parcool_castaway") != 1) {
                throw new GameTestAssertException("4->3->4 round-trip lost perk.parcool_castaway rank");
            }
            if (reSaved.getInt("passive.parcool_fast_run_speed") != 3) {
                throw new GameTestAssertException("4->3->4 round-trip lost passive.parcool_fast_run_speed level");
            }

            // Verify stamina passives modify native ParCool 3.4.3.3-NF attributes
            Holder<Attribute> maxStamAttr = BuiltInRegistries.ATTRIBUTE
                    .getHolder(ResourceLocation.fromNamespaceAndPath("parcool", "max_stamina"))
                    .orElse(null);
            Holder<Attribute> recovAttr = BuiltInRegistries.ATTRIBUTE
                    .getHolder(ResourceLocation.fromNamespaceAndPath("parcool", "stamina_recovery"))
                    .orElse(null);
            if (maxStamAttr == null || recovAttr == null) {
                throw new GameTestAssertException("Missing parcool:max_stamina or parcool:stamina_recovery in 3.4.3.3-NF");
            }
            double baseMax = player.getAttributeValue(maxStamAttr);
            double baseRecov = player.getAttributeValue(recovAttr);

            Passive maxPassive = RegistryPassives.PARCOOL_MAX_STAMINA.get();
            Passive recovPassive = RegistryPassives.PARCOOL_STAMINA_RECOVERY.get();
            cap.addPassiveLevel(maxPassive, maxPassive.getMaxLevel());
            cap.addPassiveLevel(recovPassive, recovPassive.getMaxLevel());
            RegistryAttributes.modifierAttributes(player);

            if (player.getAttributeValue(maxStamAttr) <= baseMax || player.getAttributeValue(recovAttr) <= baseRecov) {
                throw new GameTestAssertException("ParCool 3.4.3.3-NF stamina passives did not modify native attributes");
            }

            // Verify parcool namespace ownership prevents generic auto-gating of guide/ziplines
            if (!LockProviderRegistry.suppressesGenerated("generic", "parcool:parcool_guide")) {
                throw new GameTestAssertException("LockProviderRegistry must claim parcool: namespace on 3.4.3.3-NF");
            }

            // Budget-exempt ParCool perks still obey perkSwapCooldownTicks, while dormant retained ranks
            // can still be cleared via TogglePerkSP without cooldown block.
            int prevSwap = cfg.perkSwapCooldownTicks;
            try {
                cfg.parcoolPerksCountTowardBudget = false;
                cfg.perkSwapCooldownTicks = 200;
                com.otectus.runicskills.network.PacketRateLimiter.clearPlayer(player.getUUID());
                new com.otectus.runicskills.network.packet.common.TogglePerkSP(RegistryPerks.PARCOOL_CRAWL.get(), 1)
                        .handle(com.otectus.runicskills.gametest.TestPayloadContexts.serverbound(player));
                if (cap.getPerkRank(RegistryPerks.PARCOOL_CRAWL.get()) != 1
                        || cap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 200) {
                    throw new GameTestAssertException("Budget-exempt ParCool perk must start perkSwapCooldownTicks");
                }

                com.otectus.runicskills.network.PacketRateLimiter.clearPlayer(player.getUUID());
                new com.otectus.runicskills.network.packet.common.TogglePerkSP(RegistryPerks.PARCOOL_FAST_RUN.get(), 1)
                        .handle(com.otectus.runicskills.gametest.TestPayloadContexts.serverbound(player));
                if (cap.getPerkRank(RegistryPerks.PARCOOL_FAST_RUN.get()) != 0) {
                    throw new GameTestAssertException("Budget-exempt ParCool perk bypassed active perkSwapCooldownTicks");
                }

                // Clearing retained dormant parcool_castaway=1 -> 0 succeeds even during swap cooldown.
                com.otectus.runicskills.network.PacketRateLimiter.clearPlayer(player.getUUID());
                new com.otectus.runicskills.network.packet.common.TogglePerkSP(castaway, 0)
                        .handle(com.otectus.runicskills.gametest.TestPayloadContexts.serverbound(player));
                if (cap.getPerkRank(castaway) != 0) {
                    throw new GameTestAssertException("TogglePerkSP refused to clear retained dormant parcool_castaway rank");
                }
            } finally {
                cfg.perkSwapCooldownTicks = prevSwap;
            }

            helper.succeed();
        } finally {
            cfg.parcoolPerksCountTowardBudget = prevCount;
        }
    }

    private static void primeSyncedActionInfo(Object actionInfo) throws Exception {
        Constructor<?> clientRemoteCtor = Class.forName("com.alrex.parcool.common.info.ClientSetting$Remote")
                .getDeclaredConstructor();
        clientRemoteCtor.setAccessible(true);
        Object clientSetting = clientRemoteCtor.newInstance();

        Constructor<?> serverRemoteCtor = Class.forName("com.alrex.parcool.common.info.ServerLimitation$Remote")
                .getDeclaredConstructor();
        serverRemoteCtor.setAccessible(true);
        Object serverLimitation = serverRemoteCtor.newInstance();

        Class<?> clientSettingCls = Class.forName("com.alrex.parcool.common.info.ClientSetting");
        Class<?> serverLimitationCls = Class.forName("com.alrex.parcool.common.info.ServerLimitation");
        actionInfo.getClass().getMethod("setClientSetting", clientSettingCls).invoke(actionInfo, clientSetting);
        actionInfo.getClass().getMethod("setServerLimitation", serverLimitationCls).invoke(actionInfo, serverLimitation);
    }

    private static Object getParkourability(Player player) throws Exception {
        Class<?> pkCls = Class.forName("com.alrex.parcool.common.attachment.common.Parkourability");
        Object pk = pkCls.getMethod("get", Player.class).invoke(null, player);
        if (pk == null) {
            throw new GameTestAssertException("ParCool 3.4.3.3-NF Parkourability attachment missing on player");
        }
        return pk;
    }
}
