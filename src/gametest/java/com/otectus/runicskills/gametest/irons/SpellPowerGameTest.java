package com.otectus.runicskills.gametest.irons;

import com.mojang.authlib.GameProfile;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.powers.PowerRuntime;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistrySkills;
import com.otectus.runicskills.registry.RunicAttributeModifiers;
import com.otectus.runicskills.registry.powers.Power;
import com.otectus.runicskills.registry.powers.PowerEligibility;
import com.otectus.runicskills.registry.powers.PowerTier;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;

@PrefixGameTestTemplate(false)
public final class SpellPowerGameTest {
    public static final class BarrageProcs {
        private final UUID player;
        int count;
        BarrageProcs(UUID player) { this.player = player; }
        @net.neoforged.bus.api.SubscribeEvent
        public void onProc(com.otectus.runicskills.event.PowerProcEvent event) {
            if (event.getEntity().getUUID().equals(player)
                    && event.getPower() == RegistryPowers.ARCANISTS_BARRAGE.get()) count++;
        }
    }

    @GameTest(template = "empty", templateNamespace = "runicskills")
    public static void crimsonTitheIgnoresUncommittedDamageAndOverkill(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        equipChain(player, RegistryPowers.CRIMSON_TITHE.get());
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.OnDatapackSyncEvent(
                helper.getLevel().getServer().getPlayerList(), player));
        player.setHealth(10);
        var source = SpellDamageSource.source(player, SpellRegistry.BLOOD_SLASH_SPELL.get());
        var victim = EntityType.PIG.create(helper.getLevel());
        NeoForge.EVENT_BUS.post(new io.redspace.ironsspellbooks.api.events.SpellDamageEvent(victim, 100, source));
        helper.assertTrue(player.getHealth() == 10, "spell damage before health commitment healed Crimson Tithe");
        // Absorption is capped by generic.max_absorption (0 by default) since 1.20.2.
        victim.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_ABSORPTION).setBaseValue(20);
        victim.setAbsorptionAmount(20);
        victim.hurt(source, 4);
        helper.assertTrue(player.getHealth() == 10, "fully absorbed damage healed Crimson Tithe");
        var weak = EntityType.PIG.create(helper.getLevel());
        weak.setHealth(1);
        weak.hurt(source, 100);
        helper.assertTrue(Math.abs(player.getHealth() - 10.1f) < .001,
                "Crimson Tithe healed more than its share of the target's remaining health");
        PowerRuntime.clearPlayer(player.getUUID());
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "runicskills")
    public static void spellProjectileBarrageHasOnlyOneEchoCounter(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        equipChain(player, RegistryPowers.ARCANISTS_BARRAGE.get());
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.OnDatapackSyncEvent(
                helper.getLevel().getServer().getPlayerList(), player));
        var victim = EntityType.IRON_GOLEM.create(helper.getLevel());
        BarrageProcs observer = new BarrageProcs(player.getUUID());
        NeoForge.EVENT_BUS.register(observer);
        try {
            for (int hit = 0; hit < 10; hit++) {
                var projectile = new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), player, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
                var source = SpellDamageSource.source(projectile, player, SpellRegistry.BLOOD_SLASH_SPELL.get());
                var spell = new io.redspace.ironsspellbooks.api.events.SpellDamageEvent(victim, 2, source);
                NeoForge.EVENT_BUS.post(spell);
                NeoForge.EVENT_BUS.post(new com.otectus.runicskills.common.combat.RunicHurtEvent(
                        victim, source, spell.getAmount()));
            }
            helper.assertTrue(observer.count == 1, "one sequence of ten spell projectiles emitted "
                    + observer.count + " Barrage procs instead of one");
        } finally {
            NeoForge.EVENT_BUS.unregister(observer);
            new com.otectus.runicskills.registry.events.VanillaPowerEventDispatcher()
                    .onLogout(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(player));
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "runicskills")
    public static void manaShieldNeverRoundsItsProtectionAboveTheConfiguredShare(GameTestHelper helper) {
        com.otectus.runicskills.gametest.GameplayStabilizationGameTest
                .manaShieldNeverRoundsItsProtectionAboveTheConfiguredShare(helper);
    }

    @GameTest(template = "empty", templateNamespace = "runicskills")
    public static void allSpellSchoolPowersRegisterAndQualify(GameTestHelper helper) {
        int count = 0;
        for (Power power : RegistryPowers.getCachedValues()) {
            if (!"irons_spellbooks".equals(power.requiredModId)) continue;
            ServerPlayer player = player(helper);
            equipChain(player, power);
            helper.assertTrue(PowerEligibility.evaluateActive(player, power).eligible(),
                    "unreachable spell Power " + power.getName());
            count++;
        }
        helper.assertTrue(count == 48, "expected 45 spell-school Powers and 3 spell-only category Crowns, got " + count);
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "runicskills")
    public static void harvestRequiresLowHealthBeforeTheKillingBloodHit(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        equipChain(player, RegistryPowers.HARVEST_THE_WEAK.get());
        // ISS builds its spell configuration during native login/datapack synchronization.
        // A packet-connected fixture alone skips login and otherwise reports the default
        // Evocation school for every spell until some unrelated test happens to log in.
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.OnDatapackSyncEvent(
                helper.getLevel().getServer().getPlayerList(), player));
        // Obtain the registered native instance directly instead of assuming a string alias
        // or relying on a list of spells enabled by the current spell configuration.
        var bloodSpell = SpellRegistry.BLOOD_SLASH_SPELL.get();
        var source = SpellDamageSource.source(player, bloodSpell);
        helper.assertTrue(com.otectus.runicskills.registry.powers.PowerSchool.BLOOD.equals(source.spell().getSchoolType().getId()),
                "native blood-school fixture resolved " + source.spell().getSchoolType().getId()
                        + " for " + source.spell().getSpellResource() + "; expected "
                        + com.otectus.runicskills.registry.powers.PowerSchool.BLOOD);
        helper.assertTrue(PowerEligibility.evaluateActive(player, RegistryPowers.HARVEST_THE_WEAK.get()).eligible(),
                "Harvest fixture does not meet its prerequisites");
        var healthy = EntityType.PIG.create(helper.getLevel());
        healthy.hurt(source, 100);
        helper.assertTrue(player.getAttribute(Attributes.MAX_HEALTH).getModifier(RunicAttributeModifiers.HARVEST_THE_WEAK) == null,
                "one-shotting a healthy target incorrectly counted as a low-health kill");
        var recovered = EntityType.PIG.create(helper.getLevel());
        recovered.setHealth(2);
        helper.assertTrue(recovered.hurt(source, .5F) && !recovered.isDeadOrDying(),
                "low-health nonfatal hit did not reach the fixture");
        recovered.setHealth(recovered.getMaxHealth());
        helper.assertTrue(recovered.hurt(source, 100) && recovered.isDeadOrDying(),
                "recovered target did not receive its native fatal hit");
        helper.assertTrue(player.getAttribute(Attributes.MAX_HEALTH).getModifier(RunicAttributeModifiers.HARVEST_THE_WEAK) == null,
                "a previous low-health hit qualified a healed victim's later killing hit");
        ServerPlayer rescued = player(helper);
        var phoenix = RegistryPerks.PHOENIX_RISING.get();
        SkillCapability.get(rescued).setPerkRank(phoenix, 1);
        helper.assertTrue(phoenix.isEnabled(rescued), "rescue fixture does not qualify for Phoenix Rising");
        // A newly constructed ServerPlayer receives 60 native spawn-protection ticks. Let
        // those expire through its normal tick method before exercising the real hurt path.
        for (int tick = 0; tick < 60; tick++) rescued.tick();
        rescued.setHealth(2);
        // GameTestServer leaves PvP disabled. Enable it only around this synchronous native
        // player-vs-player hit, restoring the server setting even if an event listener fails.
        var server = helper.getLevel().getServer();
        boolean pvp = server.isPvpAllowed();
        boolean fatalHitApplied;
        try {
            server.setPvpAllowed(true);
            fatalHitApplied = rescued.hurt(source, 100);
        } finally {
            server.setPvpAllowed(pvp);
        }
        helper.assertTrue(fatalHitApplied, "native fatal blood hit was refused before the damage/death pipeline");
        helper.assertTrue(!rescued.isDeadOrDying() && rescued.getHealth() > 2,
                "Phoenix Rising did not cancel the native fatal blood hit");
        helper.assertTrue(player.getAttribute(Attributes.MAX_HEALTH).getModifier(RunicAttributeModifiers.HARVEST_THE_WEAK) == null,
                "rescuing a low-health target incorrectly counted as a Harvest kill");
        var weak = EntityType.PIG.create(helper.getLevel());
        weak.setHealth(2);
        helper.assertTrue(weak.hurt(source, 100) && weak.isDeadOrDying(), "native blood hit did not kill the weak fixture");
        var modifier = player.getAttribute(Attributes.MAX_HEALTH).getModifier(RunicAttributeModifiers.HARVEST_THE_WEAK);
        helper.assertTrue(modifier != null && modifier.amount() == 1,
                "blood kill did not grant exactly one HP; modifier=" + modifier + "; eligibility="
                        + PowerEligibility.evaluateActive(player, RegistryPowers.HARVEST_THE_WEAK.get()));
        PowerRuntime.clearPlayer(player.getUUID());
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "runicskills")
    public static void unraveledHonorsSavedDebtBeforeCancelingDeath(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Power power = RegistryPowers.UNRAVELED.get();
        equipChain(player, power);
        // Inside the 3x3x3 template: the 1.21.1 runner caps each test box with a barrier
        // ceiling at the template's top (relative y 3), so the point above it is no longer open air.
        var destination = net.minecraft.world.phys.Vec3.atBottomCenterOf(
                helper.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1)));
        player.setPos(destination);
        helper.assertTrue(player.level().noCollision(player, player.getBoundingBox()),
                "rewind fixture destination must be safe");
        long now = player.level().getGameTime();
        for (long tick = now - 60; tick <= now; tick++) {
            PowerRuntime.PositionBuffer.push(player.getUUID(), destination, 0, tick);
        }
        var bypass = new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(player,
                player.damageSources().genericKill());
        NeoForge.EVENT_BUS.post(bypass);
        helper.assertTrue(!bypass.isCanceled(), "Unraveled overrode invulnerability-bypassing death");
        SkillCapability.get(player).powerCooldowns.put(power.getName(), now + 100);
        var cooling = new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(player,
                player.damageSources().generic());
        NeoForge.EVENT_BUS.post(cooling);
        helper.assertTrue(!cooling.isCanceled(), "saved cooldown debt allowed another death rescue");

        SkillCapability.get(player).powerCooldowns.remove(power.getName());
        PowerRuntime.InternalCooldowns.reduceRemaining(player.getUUID(), java.util.List.of(power.getName()), 1, now);
        player.setHealth(1);
        var ready = new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(player,
                player.damageSources().generic());
        NeoForge.EVENT_BUS.post(ready);
        helper.assertTrue(ready.isCanceled() && player.getHealth() > 1,
                "ready Unraveled with complete safe history did not rescue the player");
        helper.assertTrue(SkillCapability.get(player).powerCooldowns.getOrDefault(power.getName(), 0L) > now,
                "successful rescue did not save its next cooldown");
        PowerRuntime.clearPlayer(player.getUUID());
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "runicskills")
    public static void groveDamageAndHealingHalvesCommitThroughEvents(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Power grove = RegistryPowers.THE_GROVE_REMEMBERS.get();
        equipChain(player, grove);
        var victim = EntityType.PIG.create(helper.getLevel());
        victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200));
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200));
        victim.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        victim.hurt(player.damageSources().playerAttack(player), 1);
        LivingHealEvent heal = new LivingHealEvent(victim, 4);
        NeoForge.EVENT_BUS.post(heal);
        helper.assertTrue(heal.getAmount() == 2, "qualifying hit did not suppress healing");
        SkillCapability.get(player).unequipPower(grove);
        LivingHealEvent after = new LivingHealEvent(victim, 4);
        NeoForge.EVENT_BUS.post(after);
        helper.assertTrue(after.getAmount() == 4, "unequipped Grove retained its wound");
        PowerRuntime.clearPlayer(player.getUUID());
        helper.succeed();
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = com.otectus.runicskills.gametest.MockPlayers.connectedServerPlayer(helper,
                "spell_" + UUID.randomUUID().toString().substring(0, 8));
        for (var skill : RegistrySkills.getCachedValues()) {
            SkillCapability.get(player).setSkillLevel(skill, HandlerCommonConfig.HANDLER.instance().skillMaxLevel);
        }
        return player;
    }

    private static void equipChain(ServerPlayer player, Power power) {
        SkillCapability cap = SkillCapability.get(player);
        for (PowerTier tier : PowerTier.values()) {
            if (tier.ordinal() >= power.tier.ordinal()) continue;
            RegistryPowers.getBySchool(power.schoolId).stream().filter(candidate -> candidate.tier == tier)
                    .findFirst().ifPresent(cap::equipPower);
        }
        cap.equipPower(power);
    }
}
