package com.otectus.runicskills.gametest.epicfight;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.combat.ForeignCombatHooks;
import com.otectus.runicskills.common.combat.RunicHurtEvent;
import com.otectus.runicskills.common.combat.TwoHandedWielding;
import com.otectus.runicskills.config.models.LockItem;
import com.otectus.runicskills.gametest.MockPlayers;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.handler.HandlerLockItemsConfig;
import com.otectus.runicskills.handler.HandlerSkill;
import com.otectus.runicskills.integration.EpicFightCompatibilityStatus;
import com.otectus.runicskills.integration.EpicFightPresence;
import com.otectus.runicskills.integration.ParCoolCompatibilityStatus;
import com.otectus.runicskills.integration.ParCoolPresence;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistrySkills;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import yesman.epicfight.api.neoevent.playerpatch.AttackPhaseEndEvent;
import yesman.epicfight.api.neoevent.playerpatch.ComboAttackEvent;
import yesman.epicfight.api.neoevent.playerpatch.DodgeSuccessEvent;
import yesman.epicfight.api.neoevent.playerpatch.SkillCastEvent;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Live NeoForge 1.21.1 GameTests for Epic Fight (21.18.0) and ParCool / Epic ParCool coexistence.
 * Runs under {@code -PepicfightProfile=true} (and combined triple-coexistence profiles).
 */
@PrefixGameTestTemplate(false)
public class EpicFightIntegrationGameTest {

    private static final String EMPTY = "empty";

    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void epicFightProfileVerifiedAndTitansGripTwoHandedSourceActive(GameTestHelper helper) {
        if (!EpicFightPresence.isSupported()) {
            throw new GameTestAssertException("Expected supported Epic Fight profile, got "
                    + EpicFightPresence.profile() + " (" + EpicFightPresence.verificationDetail() + ")");
        }
        EpicFightCompatibilityStatus.State state = EpicFightCompatibilityStatus.effectiveState();
        if (state != EpicFightCompatibilityStatus.State.VERIFIED
                && state != EpicFightCompatibilityStatus.State.COMPATIBLE_API) {
            throw new GameTestAssertException("Expected active Epic Fight compatibility status, got "
                    + EpicFightCompatibilityStatus.describe());
        }
        if (!com.otectus.runicskills.registry.availability.Availability.isNative(RegistryPerks.TITANS_GRIP)) {
            throw new GameTestAssertException("Titan's Grip must be available when Epic Fight is installed");
        }
        if (!TwoHandedWielding.sourceNames().contains(EpicFightPresence.MOD_ID)) {
            throw new GameTestAssertException("TwoHandedWielding must include epicfight source");
        }

        Item greatsword = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("epicfight", "iron_greatsword"));
        if (greatsword == null || greatsword == Items.AIR) {
            throw new GameTestAssertException("Missing epicfight:iron_greatsword in registry");
        }
        if (!TwoHandedWielding.isTwoHanded(new ItemStack(greatsword))) {
            throw new GameTestAssertException("epicfight:iron_greatsword must report two-handed to Titan's Grip");
        }
        if (TwoHandedWielding.isTwoHanded(new ItemStack(Items.IRON_SWORD))) {
            throw new GameTestAssertException("One-handed minecraft:iron_sword must not report two-handed");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void preInvocationAttackSkillAndGuardGatesEnforceLocksBeforeStaminaSpend(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        boolean prevLocks = cfg.enableItemLocks;
        boolean prevEf = cfg.enableEpicFightIntegration;
        List<LockItem> prevList = new ArrayList<>(HandlerLockItemsConfig.HANDLER.instance().lockItemList);
        ServerPlayer player = null;
        try {
            cfg.enableItemLocks = true;
            cfg.enableEpicFightIntegration = true;
            HandlerLockItemsConfig.HANDLER.instance().lockItemList = List.of(
                    new LockItem("minecraft:diamond_sword", new LockItem.Skill("strength", 20)),
                    new LockItem("minecraft:iron_sword", new LockItem.Skill("dexterity", 18)),
                    new LockItem("minecraft:shield", new LockItem.Skill("endurance", 16)));
            HandlerSkill.getSkill();

            player = MockPlayers.onlineServerPlayer(helper, "ef_gates");
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            ServerPlayerPatch patch = requirePatch(player);
            patch.toEpicFightMode(false);
            SkillCapability cap = SkillCapability.get(player);
            cap.setSkillLevel(RegistrySkills.STRENGTH.get(), 1);
            cap.setSkillLevel(RegistrySkills.DEXTERITY.get(), 1);
            cap.setSkillLevel(RegistrySkills.ENDURANCE.get(), 1);

            float fullStamina = patch.getMaxStamina();
            patch.setStamina(fullStamina);

            // 1. Locked mainhand weapon blocks ComboAttackEvent and SkillCastEvent before stamina spend in Survival,
            //    while Creative mode remains exempt per item-lock contract.
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            ComboAttackEvent creativeExempt = NeoForge.EVENT_BUS.post(new ComboAttackEvent(patch));
            if (creativeExempt.isCanceled()) {
                throw new GameTestAssertException("Creative player must remain exempt from Epic Fight item locks");
            }
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);

            ComboAttackEvent comboLocked = NeoForge.EVENT_BUS.post(new ComboAttackEvent(patch));
            if (!comboLocked.isCanceled()) {
                throw new GameTestAssertException("ComboAttackEvent with locked mainhand sword must be cancelled");
            }

            SkillContainer comboSlot = patch.getSkill(SkillSlots.COMBO_ATTACKS);
            SkillCastEvent castLocked = new SkillCastEvent(patch, comboSlot, new CompoundTag());
            castLocked.setSkillExecutable(true);
            castLocked.setStateExecutable(true);
            NeoForge.EVENT_BUS.post(castLocked);
            if (castLocked.isSkillExecutable() || !castLocked.isCanceled()) {
                throw new GameTestAssertException("SkillCastEvent (COMBO_ATTACKS) with locked mainhand must be vetoed");
            }
            if (Math.abs(patch.getStamina() - fullStamina) > 1e-4F) {
                throw new GameTestAssertException("Vetoed SkillCastEvent must not debit Epic Fight stamina");
            }

            // 2. DODGE skill is never blocked by a locked weapon in hand
            SkillContainer dodgeSlot = patch.getSkill(SkillSlots.DODGE);
            if (dodgeSlot != null && dodgeSlot.getSkill() != null) {
                SkillCastEvent dodgeCast = new SkillCastEvent(patch, dodgeSlot, new CompoundTag());
                dodgeCast.setSkillExecutable(true);
                dodgeCast.setStateExecutable(true);
                NeoForge.EVENT_BUS.post(dodgeCast);
                if (!dodgeCast.isSkillExecutable() || dodgeCast.isCanceled()) {
                    throw new GameTestAssertException("DODGE skill must not be blocked by weapon item locks");
                }
            }

            // 3. Dual-wield with unlocked mainhand (wooden sword) + locked offhand (iron sword) is blocked
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_SWORD));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.IRON_SWORD));
            ComboAttackEvent dualLocked = NeoForge.EVENT_BUS.post(new ComboAttackEvent(patch));
            if (!dualLocked.isCanceled()) {
                throw new GameTestAssertException("Dual-wield attack with locked offhand sword must be cancelled");
            }

            // 4. Raising Strength to 20 unlocks mainhand diamond sword attack
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            cap.setSkillLevel(RegistrySkills.STRENGTH.get(), 20);
            ComboAttackEvent comboUnlocked = NeoForge.EVENT_BUS.post(new ComboAttackEvent(patch));
            if (comboUnlocked.isCanceled()) {
                throw new GameTestAssertException("ComboAttackEvent should succeed once Strength requirement is met");
            }

            helper.succeed();
        } finally {
            MockPlayers.logOut(player);
            HandlerLockItemsConfig.HANDLER.instance().lockItemList = prevList;
            HandlerSkill.getSkill();
            cfg.enableItemLocks = prevLocks;
            cfg.enableEpicFightIntegration = prevEf;
        }
    }

    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void offhandSwapDamageBackstopAndMultiTargetSweepSinglePrimaryProc(GameTestHelper helper) {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        boolean prevLocks = cfg.enableItemLocks;
        List<LockItem> prevList = new ArrayList<>(HandlerLockItemsConfig.HANDLER.instance().lockItemList);
        ServerPlayer player = null;
        Zombie z1 = null;
        Zombie z2 = null;
        try {
            cfg.enableItemLocks = true;
            HandlerLockItemsConfig.HANDLER.instance().lockItemList = List.of(
                    new LockItem("minecraft:diamond_sword", new LockItem.Skill("strength", 25)),
                    new LockItem("minecraft:iron_axe", new LockItem.Skill("strength", 18)));
            HandlerSkill.getSkill();

            player = MockPlayers.onlineServerPlayer(helper, "ef_sweep");
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            ServerPlayerPatch patch = requirePatch(player);
            SkillCapability cap = SkillCapability.get(player);
            cap.setSkillLevel(RegistrySkills.STRENGTH.get(), 10);

            z1 = new Zombie(EntityType.ZOMBIE, helper.getLevel());
            z2 = new Zombie(EntityType.ZOMBIE, helper.getLevel());
            z1.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1.0, 1.5)));
            z2.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1.0, 1.5)));
            helper.getLevel().addFreshEntity(z1);
            helper.getLevel().addFreshEntity(z2);

            ItemStack unlockedWoodSword = new ItemStack(Items.WOODEN_SWORD);
            ItemStack lockedOffhandAxe = new ItemStack(Items.IRON_AXE);
            ItemStack lockedDiamondSword = new ItemStack(Items.DIAMOND_SWORD);

            // Offhand strike using locked iron_axe while mainhand holds unlocked wooden_sword -> blocked
            player.setItemInHand(InteractionHand.MAIN_HAND, unlockedWoodSword);
            player.setItemInHand(InteractionHand.OFF_HAND, lockedOffhandAxe);
            EpicFightDamageSource offhandHit = new EpicFightDamageSource(player.damageSources().playerAttack(player))
                    .setUsedItem(lockedOffhandAxe);
            LivingIncomingDamageEvent offhandAttack = NeoForge.EVENT_BUS.post(
                    new LivingIncomingDamageEvent(z1, new DamageContainer(offhandHit, 6.0F)));
            if (!offhandAttack.isCanceled()) {
                throw new GameTestAssertException("Offhand EpicFightDamageSource with locked axe must be cancelled");
            }

            // Mid-animation hotbar swap: source recorded earlier unlockedWoodSword copy, but current mainhand is lockedDiamondSword -> blocked
            player.setItemInHand(InteractionHand.MAIN_HAND, lockedDiamondSword);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            EpicFightDamageSource swappedHit = new EpicFightDamageSource(player.damageSources().playerAttack(player))
                    .setUsedItem(new ItemStack(Items.WOODEN_SWORD));
            LivingIncomingDamageEvent swappedAttack = NeoForge.EVENT_BUS.post(
                    new LivingIncomingDamageEvent(z1, new DamageContainer(swappedHit, 9.0F)));
            if (!swappedAttack.isCanceled()) {
                throw new GameTestAssertException("Mid-animation hotbar swap into locked diamond sword must be cancelled");
            }

            // Multi-target sweep deduplication: primary swing proc claims once per phase, per-target WEAPON_MASTER scales both targets
            player.setItemInHand(InteractionHand.MAIN_HAND, unlockedWoodSword);
            cap.setSkillLevel(RegistrySkills.STRENGTH.get(), 32);
            cap.setPerkRank(RegistryPerks.WEAPON_MASTER.get(), 1);

            NeoForge.EVENT_BUS.post(new ComboAttackEvent(patch));

            EpicFightDamageSource sweepHit1 = new EpicFightDamageSource(player.damageSources().playerAttack(player))
                    .setUsedItem(unlockedWoodSword);
            EpicFightDamageSource sweepHit2 = new EpicFightDamageSource(player.damageSources().playerAttack(player))
                    .setUsedItem(unlockedWoodSword);

            if (!ForeignCombatHooks.claimPrimarySwingEffect(player, sweepHit1, "cleave")) {
                throw new GameTestAssertException("First target in sweep must win primary swing claim");
            }
            if (ForeignCombatHooks.claimPrimarySwingEffect(player, sweepHit2, "cleave")) {
                throw new GameTestAssertException("Second target in same sweep phase must NOT re-trigger primary swing proc");
            }

            RunicHurtEvent hurt1 = NeoForge.EVENT_BUS.post(new RunicHurtEvent(z1, sweepHit1, 10.0F));
            RunicHurtEvent hurt2 = NeoForge.EVENT_BUS.post(new RunicHurtEvent(z2, sweepHit2, 10.0F));
            if (hurt1.getAmount() <= 10.0F || hurt2.getAmount() <= 10.0F) {
                throw new GameTestAssertException("Per-target WEAPON_MASTER bonus must still apply to each target in sweep");
            }

            NeoForge.EVENT_BUS.post(new AttackPhaseEndEvent(patch, null, null, 0));
            if (!ForeignCombatHooks.claimPrimarySwingEffect(player, sweepHit1, "cleave")) {
                throw new GameTestAssertException("Next attack phase after AttackPhaseEndEvent must allow primary swing claim");
            }

            helper.succeed();
        } finally {
            if (z1 != null) z1.discard();
            if (z2 != null) z2.discard();
            MockPlayers.logOut(player);
            HandlerLockItemsConfig.HANDLER.instance().lockItemList = prevList;
            HandlerSkill.getSkill();
            cfg.enableItemLocks = prevLocks;
        }
    }

    @GameTest(template = EMPTY, templateNamespace = RunicSkills.MOD_ID)
    public static void dodgeSuccessOpensPhantomStrikeOnceAndParCoolCoexistenceIsClean(GameTestHelper helper) {
        ServerPlayer player = null;
        Zombie z1 = null;
        try {
            player = MockPlayers.onlineServerPlayer(helper, "ef_dodge");
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            ServerPlayerPatch patch = requirePatch(player);
            SkillCapability cap = SkillCapability.get(player);
            cap.setSkillLevel(RegistrySkills.DEXTERITY.get(), 32);
            cap.setPerkRank(RegistryPerks.PHANTOM_STRIKE.get(), 1);

            z1 = new Zombie(EntityType.ZOMBIE, helper.getLevel());
            z1.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1.0, 1.5)));
            helper.getLevel().addFreshEntity(z1);

            ItemStack sword = new ItemStack(Items.WOODEN_SWORD);
            player.setItemInHand(InteractionHand.MAIN_HAND, sword);

            EpicFightDamageSource baseHit = new EpicFightDamageSource(player.damageSources().playerAttack(player))
                    .setUsedItem(sword);
            RunicHurtEvent beforeDodge = NeoForge.EVENT_BUS.post(new RunicHurtEvent(z1, baseHit, 10.0F));
            float baselineAmount = beforeDodge.getAmount();

            NeoForge.EVENT_BUS.post(new DodgeSuccessEvent(patch, player.damageSources().generic(), player.position()));

            RunicHurtEvent firstPostDodge = NeoForge.EVENT_BUS.post(new RunicHurtEvent(z1, baseHit, 10.0F));
            if (firstPostDodge.getAmount() <= baselineAmount) {
                throw new GameTestAssertException("Epic Fight DodgeSuccessEvent did not activate Phantom Strike bonus");
            }

            RunicHurtEvent secondPostDodge = NeoForge.EVENT_BUS.post(new RunicHurtEvent(z1, baseHit, 10.0F));
            if (Math.abs(secondPostDodge.getAmount() - baselineAmount) > 1e-4F) {
                throw new GameTestAssertException("Phantom Strike window must be consumed once, not duplicated");
            }

            if (ParCoolPresence.isModLoaded()) {
                ParCoolCompatibilityStatus.State pcState = ParCoolCompatibilityStatus.state();
                if (pcState != ParCoolCompatibilityStatus.State.V4_VERIFIED
                        && pcState != ParCoolCompatibilityStatus.State.V3_VERIFIED) {
                    throw new GameTestAssertException("Coexisting ParCool should remain verified, got "
                            + ParCoolCompatibilityStatus.describe());
                }
                if (!EpicFightCompatibilityStatus.capabilities().containsKey("parcool_coexistence")) {
                    throw new GameTestAssertException("Missing parcool_coexistence diagnostic entry");
                }
            }

            helper.succeed();
        } finally {
            if (z1 != null) z1.discard();
            MockPlayers.logOut(player);
        }
    }

    private static ServerPlayerPatch requirePatch(ServerPlayer player) {
        ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
        if (patch == null) {
            throw new GameTestAssertException("ServerPlayerPatch attachment missing on online ServerPlayer");
        }
        return patch;
    }
}
