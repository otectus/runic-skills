package com.otectus.runicskills.gametest;

import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.config.models.LockItem;
import com.otectus.runicskills.config.snapshot.GameplayConfigSnapshot;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.handler.HandlerLockItemsConfig;
import com.otectus.runicskills.handler.HandlerSkill;
import com.otectus.runicskills.integration.lock.GateRule;
import com.otectus.runicskills.integration.lock.GateRuleIndex;
import com.otectus.runicskills.integration.lock.GateSource;
import com.otectus.runicskills.integration.lock.GateTarget;
import com.otectus.runicskills.integration.lock.LockAction;
import com.otectus.runicskills.integration.lock.auto.AutoGateEngine;
import com.otectus.runicskills.registry.RegistrySkills;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Gun firing scenarios shared by the gun mods whose server shot path posts a cancellable
 * {@code GunFireEvent.Pre}: Scorched Guns 2 and MrCrayfish's Gun Mod, which it forked.
 *
 * <p>Every shot goes through the mod's own {@code ServerPlayHandler.handleShoot}, which is what the
 * shoot packet's queued work runs on the server thread, so the handler under test is reached exactly
 * as a dedicated server reaches it: on the logical server, for a player who is not the local client
 * player. Through 2.4.0 the handler threw out of that path for every Survival shooter (it asked the
 * client-only capability bridge on the server), which is the regression these scenarios pin. This
 * class names no type from either mod; each mod's test class supplies a {@link GunMod} and is
 * registered only when that mod is loaded.
 */
public final class GunFireScenarios {
    private static final ResourceLocation RUNIC_CHANNEL = new ResourceLocation("runicskills", "network");
    private static final String AMMO = "AmmoCount";

    private GunFireScenarios() {}

    /** The few things that differ between the two mods: the gun, the native shot call and its traces. */
    public interface GunMod {
        /** Prefix for the mock players' names, unique per mod so both can run in one batch. */
        String prefix();

        /** A semi-automatic gun firing one projectile per shot. */
        ResourceLocation gun();

        /** Whether {@code weapon} is this mod's gun and its datapack gun data is loaded. */
        boolean hasGunData(ItemStack weapon);

        /** Runs the mod's server shot handler for {@code player}, aiming straight up. */
        void shoot(ServerPlayer player);

        /** The cooldown the mod installs once the {@code Pre} event lets a shot through. */
        boolean hasCooldown(ServerPlayer player, ItemStack weapon);

        boolean isProjectile(Entity entity);

        /** An upstream fault the mod throws after the shot is committed; see the Scorched Guns test. */
        default boolean isPostShotFault(RuntimeException upstream) {
            return false;
        }
    }

    public static void shotsRespectEachShootersSkillsAndBypasses(GameTestHelper helper, GunMod mod) {
        String gun = mod.gun().toString();
        try (State state = new State()) {
            HandlerLockItemsConfig.HANDLER.instance().lockItemList = List.of(LockItem.unrestricted(gun));
            HandlerSkill.getSkill();
            assertShot(helper, mod, player(helper, mod, "free", 1), true);

            HandlerLockItemsConfig.HANDLER.instance().lockItemList = List.of(
                    new LockItem(gun, new LockItem.Skill("strength", 10)));
            HandlerSkill.getSkill();
            ServerPlayer low = player(helper, mod, "low", 1);
            ServerPlayer high = player(helper, mod, "high", 10);
            assertShot(helper, mod, low, false);
            assertShot(helper, mod, high, true);
            assertShot(helper, mod, low, false);

            // The refused shot must not install a native cooldown: qualification permits an
            // immediate retry by the same player with the same gun, without resetting upstream state.
            SkillCapability.get(low).setSkillLevel(RegistrySkills.STRENGTH.get(), 10);
            assertShot(helper, mod, low, true);

            ServerPlayer creative = player(helper, mod, "creative", 1);
            creative.setGameMode(GameType.CREATIVE);
            assertShot(helper, mod, creative, true);

            state.cfg.enableItemLocks = false;
            HandlerSkill.getSkill();
            assertShot(helper, mod, player(helper, mod, "disabled", 1), true);
        }
        helper.succeed();
    }

    public static void shotsUseTheUseActionOnly(GameTestHelper helper, GunMod mod) {
        try (State ignored = new State()) {
            for (LockAction action : List.of(LockAction.EQUIP, LockAction.ATTACK, LockAction.USE)) {
                GateRuleIndex.install(List.of(GateRule.requiring(GateTarget.item(mod.gun()), Set.of(action),
                        Map.of("strength", 10), GateSource.EXPLICIT_RULE, "gametest:" + mod.prefix(),
                        GateRule.SCALING_ABSOLUTE, 1)));
                HandlerSkill.getSkill();
                assertShot(helper, mod, player(helper, mod, action.name(), 1), action != LockAction.USE);
            }
        }
        helper.succeed();
    }

    /**
     * The refusal is the server's, so the feedback has to be too: one lock overlay to the shooter
     * whose shot was refused, naming the gun, and nothing at all for a shot that went through.
     */
    public static void refusedShotsTellTheShooterOnceAndAllowedShotsSayNothing(GameTestHelper helper, GunMod mod) {
        try (State ignored = new State()) {
            HandlerLockItemsConfig.HANDLER.instance().lockItemList = List.of(
                    new LockItem(mod.gun().toString(), new LockItem.Skill("strength", 10)));
            HandlerSkill.getSkill();
            ServerPlayer low = player(helper, mod, "overlay_low", 1);
            ServerPlayer high = player(helper, mod, "overlay_high", 10);
            EmbeddedChannel lowChannel = MockPlayers.channelOf(low);
            EmbeddedChannel highChannel = MockPlayers.channelOf(high);
            helper.assertTrue(lowChannel != null && highChannel != null, "the mock players have no observable channel");
            lowChannel.outboundMessages().clear();
            highChannel.outboundMessages().clear();

            assertShot(helper, mod, low, false);
            helper.assertTrue(countLockOverlays(lowChannel, mod) == 1,
                    "a refused shot sends exactly one lock overlay to the shooter, found " + countLockOverlays(lowChannel, mod));

            assertShot(helper, mod, high, true);
            helper.assertTrue(countLockOverlays(highChannel, mod) == 0, "an allowed shot sends no lock overlay");
            helper.assertTrue(countLockOverlays(lowChannel, mod) == 1, "another player's shot tells the refused shooter nothing new");
        }
        helper.succeed();
    }

    /**
     * An allowed shot is a real shot: the projectile the mod spawns reaches and hurts what the player
     * aimed at. A refused one spawns nothing, so the same target is untouched.
     */
    public static void allowedShotsHurtTheirTargetAndRefusedShotsSpawnNothing(GameTestHelper helper, GunMod mod) {
        IronGolem target = null;
        boolean judgedLater = false;
        try (State ignored = new State()) {
            HandlerLockItemsConfig.HANDLER.instance().lockItemList = List.of(
                    new LockItem(mod.gun().toString(), new LockItem.Skill("strength", 10)));
            HandlerSkill.getSkill();
            ServerPlayer low = player(helper, mod, "target_low", 1);
            ServerPlayer high = player(helper, mod, "target_high", 10);
            // This line of fire is above the 3x3x3 template, which is all the framework clears, and the
            // test worlds persist between runs: a golem left by an earlier run that failed before its
            // cleanup would still stand here and take the hit instead. Clear it, and never leave one.
            AABB lineOfFire = new AABB(low.getX() - 1.5, low.getY(), low.getZ() - 1.5,
                    low.getX() + 1.5, low.getY() + 16.0, low.getZ() + 1.5);
            helper.getLevel().getEntitiesOfClass(IronGolem.class, lineOfFire).forEach(Entity::discard);
            // Both shooters stand on the same spot and shoot straight up (pitch -90), so one target
            // hovering above them is in both lines of fire. Neither pistol spreads more than a quarter
            // of a block over that distance; the golem is 1.4 blocks wide.
            target = EntityType.IRON_GOLEM.create(helper.getLevel());
            helper.assertTrue(target != null, "no iron golem to shoot at");
            target.setNoAi(true);
            target.setPos(low.getX(), low.getY() + 3.0, low.getZ());
            helper.getLevel().addFreshEntity(target);
            IronGolem golem = target;
            float before = golem.getHealth();

            assertShot(helper, mod, low, false);
            helper.assertTrue(golem.getHealth() == before, "a refused shot must not hurt the target");

            assertShot(helper, mod, high, true);
            // Both mods tick the new projectile once inside handleShoot, and a ball fired from eye
            // height crosses the golem on that tick. Give the server a few more ticks before judging,
            // so this does not depend on that detail of any one build.
            helper.runAfterDelay(3, () -> {
                float after = golem.getHealth();
                golem.discard();
                helper.assertTrue(after < before,
                        "an allowed shot must hurt what it hits: health " + before + " -> " + after);
                helper.succeed();
            });
            judgedLater = true;
        } finally {
            if (!judgedLater && target != null) target.discard();
        }
    }

    private static ServerPlayer player(GameTestHelper helper, GunMod mod, String role, int strength) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, mod.prefix() + "_" + role);
        player.setGameMode(GameType.SURVIVAL);
        SkillCapability.get(player).setSkillLevel(RegistrySkills.STRENGTH.get(), strength);
        BlockPos origin = helper.absolutePos(new BlockPos(0, 6, 0));
        // moveTo, not setPos: both mods spawn the ball midway between the shooter's previous-tick
        // position and the current one, and a player the server never ticks keeps its previous-tick
        // position at the world origin unless both are set together.
        player.moveTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5, 0.0F, -90.0F);
        var item = ForgeRegistries.ITEMS.getValue(mod.gun());
        helper.assertTrue(item != null && ForgeRegistries.ITEMS.getKey(item).equals(mod.gun()),
                "gun fixture is not registered: " + mod.gun());
        ItemStack weapon = new ItemStack(item);
        weapon.getOrCreateTag().putInt(AMMO, 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        helper.assertTrue(mod.hasGunData(weapon), "native gun data was not loaded for " + mod.gun());
        return player;
    }

    private static void assertShot(GameTestHelper helper, GunMod mod, ServerPlayer player, boolean allowed) {
        ItemStack weapon = player.getMainHandItem();
        int ammo = weapon.getOrCreateTag().getInt(AMMO);
        String name = player.getGameProfile().getName();
        // Spawns are counted as they happen rather than by searching the level afterwards: a ball that
        // meets its target on the synchronous first tick inside handleShoot is already gone by then.
        int[] spawned = {0};
        Consumer<EntityJoinLevelEvent> spawnCounter = event -> {
            if (mod.isProjectile(event.getEntity()) && event.getLevel() == helper.getLevel()) spawned[0]++;
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, EntityJoinLevelEvent.class, spawnCounter);
        try {
            mod.shoot(player);
        } catch (RuntimeException upstream) {
            if (!mod.isPostShotFault(upstream)) {
                // The native shot path threw. Name the frames, because the GameTest reporter only logs
                // the message and the message alone cannot say whether this mod's handler or the gun
                // mod's own code is responsible.
                StringBuilder where = new StringBuilder(name + ": the native shot path threw " + upstream);
                StackTraceElement[] frames = upstream.getStackTrace();
                for (int i = 0; i < Math.min(frames.length, 8); i++) where.append("\n    at ").append(frames[i]);
                throw new GameTestAssertException(where.toString());
            }
            // Upstream, after the shot: fall through and judge the shot by what it did, exactly as a
            // live server does.
        } finally {
            MinecraftForge.EVENT_BUS.unregister(spawnCounter);
        }
        // Three signals, all written before anything the mod does after the shot: the native cooldown
        // it installs once the Pre event lets the shot through, the projectile it spawns, and the
        // ammunition it takes from a Survival shooter.
        helper.assertTrue(mod.hasCooldown(player, weapon) == allowed,
                name + ": native shot gate disagrees with expected permission " + allowed);
        helper.assertTrue(spawned[0] == (allowed ? 1 : 0),
                name + ": expected " + (allowed ? 1 : 0) + " projectile spawn(s), saw " + spawned[0]);
        int expectedAmmo = ammo - (allowed && !player.isCreative() ? 1 : 0);
        helper.assertTrue(weapon.getOrCreateTag().getInt(AMMO) == expectedAmmo,
                name + ": shot consumed the wrong amount of ammunition");
    }

    /**
     * How many {@code SkillOverlayCP} messages naming the gun are in this player's outbound queue.
     *
     * <p>Forge's {@code SimpleChannel} wraps each message in a {@link ClientboundCustomPayloadPacket}
     * on the mod's channel behind a one-byte discriminator whose value depends on registration
     * order. The message is therefore recognised by its payload: the discriminator, then exactly one
     * UTF string holding the lock key. Buffers are read from copies because the queued packets are
     * not encoded yet and moving their reader index would corrupt them.
     */
    private static int countLockOverlays(EmbeddedChannel channel, GunMod mod) {
        String gun = mod.gun().toString();
        int found = 0;
        for (Object message : channel.outboundMessages()) {
            if (!(message instanceof ClientboundCustomPayloadPacket payload)) continue;
            if (!payload.getIdentifier().equals(RUNIC_CHANNEL)) continue;
            FriendlyByteBuf copy = new FriendlyByteBuf(payload.getData().copy());
            try {
                if (copy.readableBytes() < 2) continue;
                copy.readByte();
                String key = copy.readUtf();
                if (copy.readableBytes() == 0 && key.equals(gun)) found++;
            } catch (RuntimeException notThisMessage) {
                // Some other message on the same channel; a failed decode is how we know.
            } finally {
                copy.release();
            }
        }
        return found;
    }

    private static final class State implements AutoCloseable {
        final HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        private final boolean items = cfg.enableItemLocks, automatic = cfg.enableAutoGates;
        private final List<LockItem> manual = HandlerLockItemsConfig.HANDLER.instance().lockItemList;
        private final List<GateRule> gates = GateRuleIndex.get().rules();

        State() {
            cfg.enableItemLocks = true;
            cfg.enableAutoGates = false;
            HandlerLockItemsConfig.HANDLER.instance().lockItemList = List.of();
            GateRuleIndex.clear();
        }

        @Override
        public void close() {
            cfg.enableItemLocks = items;
            cfg.enableAutoGates = automatic;
            HandlerLockItemsConfig.HANDLER.instance().lockItemList = manual;
            GateRuleIndex.install(gates);
            GameplayConfigSnapshot.clear();
            AutoGateEngine.requestRebuild();
            HandlerSkill.getSkill();
        }
    }
}
