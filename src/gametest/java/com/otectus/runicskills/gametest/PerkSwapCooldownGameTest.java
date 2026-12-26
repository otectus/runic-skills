package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.command.SkillsReloadCommand;
import com.otectus.runicskills.common.powers.PowerCooldownDebt;
import com.otectus.runicskills.common.util.PerkSwapCooldownMath;
import com.otectus.runicskills.event.PerkToggleEvent;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.network.PacketRateLimiter;
import com.otectus.runicskills.network.packet.common.TogglePerkSP;
import com.otectus.runicskills.registry.ContentGateHooks;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.perks.Perk;
import com.otectus.runicskills.registry.perks.PerkGroup;
import com.otectus.runicskills.registry.perks.PerkGroupManager;
import com.otectus.runicskills.registry.powers.Power;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

/**
 * Authoritative regression coverage for {@code perkSwapCooldownTicks}, exact once-only
 * {@link PerkToggleEvent} transitions, rate-limited toggles, budget/group/class rejection safety,
 * live {@code /skillsreload} clamping, and persistence alongside {@link PowerCooldownDebt}.
 */
@GameTestHolder(RunicSkills.MOD_ID)
@PrefixGameTestTemplate(false)
public class PerkSwapCooldownGameTest {

    private static final String EMPTY = "empty";

    @GameTest(template = EMPTY)
    public static void requestedMovementAndCombatProfileModsAreLoadedAndVerified(GameTestHelper helper) {
        String expected = System.getProperty("runicskills.expectedMovementCombatMods", "").trim();
        if (!expected.isEmpty()) {
            for (String token : expected.split(",")) {
                String spec = token.trim();
                if (spec.isEmpty()) continue;
                int colon = spec.indexOf(':');
                String modId = colon >= 0 ? spec.substring(0, colon) : spec;
                String requiredVersion = colon >= 0 ? spec.substring(colon + 1) : null;
                if (!net.minecraftforge.fml.ModList.get().isLoaded(modId)) {
                    throw new GameTestAssertException("Requested runtime profile mod '" + modId + "' did not load");
                }
                if ("parcool".equals(modId)) {
                    String detected = com.otectus.runicskills.integration.ParCoolPresence.detectedVersion();
                    if (requiredVersion != null && !requiredVersion.equals(detected)) {
                        throw new GameTestAssertException("Expected ParCool " + requiredVersion + " but loaded " + detected);
                    }
                    var state = com.otectus.runicskills.integration.ParCoolCompatibilityStatus.effectiveState();
                    if ("4.0.2.0".equals(requiredVersion)
                            && state != com.otectus.runicskills.integration.ParCoolCompatibilityStatus.State.V4_VERIFIED) {
                        throw new GameTestAssertException("ParCool 4.0.2.0 profile reported non-verified state: " + state);
                    }
                    if ("3.4.3.3".equals(requiredVersion)
                            && state != com.otectus.runicskills.integration.ParCoolCompatibilityStatus.State.V3_VERIFIED) {
                        throw new GameTestAssertException("ParCool 3.4.3.3 profile reported non-verified state: " + state);
                    }
                } else if ("epicfight".equals(modId)) {
                    var efState = com.otectus.runicskills.integration.EpicFightCompatibilityStatus.effectiveState();
                    if (efState != com.otectus.runicskills.integration.EpicFightCompatibilityStatus.State.VERIFIED
                            && efState != com.otectus.runicskills.integration.EpicFightCompatibilityStatus.State.COMPATIBLE_API) {
                        throw new GameTestAssertException("Epic Fight profile reported inactive/unverified state: " + efState);
                    }
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void tickSettingsBoundaryAndTwoPlayerIsolation(GameTestHelper helper) throws Exception {
        List<Perk> perks = ordinarySingleRankPerks(3);
        Perk first = perks.get(0);
        Perk second = perks.get(1);
        Perk third = perks.get(2);

        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        int prevSwap = cfg.perkSwapCooldownTicks;
        try {
            ServerPlayer alice = MockPlayers.connectedServerPlayer(helper, "swap_alice");
            ServerPlayer bob = MockPlayers.connectedServerPlayer(helper, "swap_bob");
            SkillCapability aliceCap = capabilityOf(alice);
            SkillCapability bobCap = capabilityOf(bob);
            unlockPerks(aliceCap, perks);
            unlockPerks(bobCap, perks);

            // 1. Default 0 allows consecutive equips immediately (outside packet rate limiter).
            cfg.perkSwapCooldownTicks = 0;
            dispatchToggle(alice, first, 1, true);
            dispatchToggle(alice, second, 1, true);
            if (aliceCap.getPerkRank(first) != 1 || aliceCap.getPerkRank(second) != 1
                    || aliceCap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 0) {
                throw new GameTestAssertException("perkSwapCooldownTicks=0 failed consecutive equips");
            }
            dispatchToggle(alice, first, 0, true);
            dispatchToggle(alice, second, 0, true);

            // 2. 20 ticks (1s): blocks at 1 tick remaining, allows on exact 1 -> 0 tick boundary.
            cfg.perkSwapCooldownTicks = 20;
            dispatchToggle(alice, first, 1, true);
            if (aliceCap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 20) {
                throw new GameTestAssertException("expected 20-tick swap cooldown, got "
                        + aliceCap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP));
            }

            // Bob is completely unaffected by Alice's swap cooldown.
            dispatchToggle(bob, second, 1, true);
            if (bobCap.getPerkRank(second) != 1 || bobCap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 20) {
                throw new GameTestAssertException("second player's swap state leaked from first player");
            }

            for (int t = 0; t < 19; t++) aliceCap.tickCooldowns();
            if (aliceCap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 1) {
                throw new GameTestAssertException("expected 1 tick remaining at boundary");
            }
            dispatchToggle(alice, second, 1, true);
            if (aliceCap.getPerkRank(second) != 0) {
                throw new GameTestAssertException("enable succeeded with 1 tick of swap cooldown remaining");
            }

            aliceCap.tickCooldowns();
            if (aliceCap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 0) {
                throw new GameTestAssertException("expected 0 ticks after final boundary tick");
            }
            dispatchToggle(alice, second, 1, true);
            if (aliceCap.getPerkRank(second) != 1 || aliceCap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 20) {
                throw new GameTestAssertException("enable failed on exact 0-tick cooldown boundary");
            }

            // 3. 1200 ticks (60s) and max 72000 ticks (clamping oversized config).
            aliceCap.setCooldown(SkillCapability.COOLDOWN_PERK_SWAP, 0);
            dispatchToggle(alice, third, 0, true);
            cfg.perkSwapCooldownTicks = 1200;
            dispatchToggle(alice, third, 1, true);
            if (aliceCap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 1200) {
                throw new GameTestAssertException("expected 1200-tick swap cooldown");
            }

            dispatchToggle(alice, third, 0, true);
            aliceCap.setCooldown(SkillCapability.COOLDOWN_PERK_SWAP, 0);
            cfg.perkSwapCooldownTicks = 99_999;
            dispatchToggle(alice, third, 1, true);
            if (aliceCap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != PerkSwapCooldownMath.MAX_CONFIGURED_TICKS) {
                throw new GameTestAssertException("expected max clamped cooldown 72000, got "
                        + aliceCap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP));
            }
        } finally {
            cfg.perkSwapCooldownTicks = prevSwap;
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void rankUpAndDisableBypassActiveSwapCooldown(GameTestHelper helper) throws Exception {
        Perk multi = multiRankPerkOrNull();
        List<Perk> singles = ordinarySingleRankPerks(2);
        Perk first = singles.get(0);
        Perk other = singles.get(1);

        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        int prevSwap = cfg.perkSwapCooldownTicks;
        try {
            cfg.perkSwapCooldownTicks = 1200;
            ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "swap_rankup");
            SkillCapability cap = capabilityOf(player);
            unlockPerks(cap, singles);

            if (multi == null) {
                Perk packMule = RegistryPerks.getPerk("pack_mule");
                if (packMule == null || !RegistryPerks.isDisabled(packMule)) {
                    throw new GameTestAssertException("expected pack_mule to be registered and disabled when no multi-rank perk is active");
                }
                cap.setSkillLevel(packMule.getSkill(), Math.max(cap.getSkillLevel(packMule.getSkill()), packMule.getLevelForRank(2)));
                dispatchToggle(player, packMule, 1, true);
                if (cap.getPerkRank(packMule) != 0 || cap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 0) {
                    throw new GameTestAssertException("disabled pack_mule must not enable or start swap cooldown");
                }
                dispatchToggle(player, first, 1, true);
                for (int t = 0; t < 50; t++) cap.tickCooldowns();
                cap.setPerkRank(packMule, 2);
                dispatchToggle(player, packMule, 0, true);
                if (cap.getPerkRank(packMule) != 0 || cap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 1150) {
                    throw new GameTestAssertException("clearing retained dormant pack_mule rank must bypass swap cooldown");
                }
                helper.succeed();
                return;
            }

            cap.setSkillLevel(multi.getSkill(), Math.max(cap.getSkillLevel(multi.getSkill()), multi.getLevelForRank(2)));
            cap.setSkillLevel(other.getSkill(), Math.max(cap.getSkillLevel(other.getSkill()), other.requiredLevel));

            // Enable rank 1 -> starts 1200-tick swap cooldown.
            dispatchToggle(player, multi, 1, true);
            if (cap.getPerkRank(multi) != 1 || cap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 1200) {
                throw new GameTestAssertException("enabling rank 1 did not start 1200-tick swap cooldown");
            }
            for (int t = 0; t < 50; t++) cap.tickCooldowns();

            // Enabling a different rank-0 perk is blocked while 1150 ticks remain.
            dispatchToggle(player, other, 1, true);
            if (cap.getPerkRank(other) != 0) {
                throw new GameTestAssertException("another rank-0 perk enabled during active swap cooldown");
            }

            // Rank-up (1 -> 2) bypasses swap cooldown and does not reset remaining ticks.
            dispatchToggle(player, multi, 2, true);
            if (cap.getPerkRank(multi) != 2 || cap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 1150) {
                throw new GameTestAssertException("rank-up 1 -> 2 must bypass swap cooldown without resetting timer");
            }

            // Disabling (2 -> 0) bypasses swap cooldown and leaves remaining timer intact.
            dispatchToggle(player, multi, 0, true);
            if (cap.getPerkRank(multi) != 0 || cap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 1150) {
                throw new GameTestAssertException("disable 2 -> 0 must bypass swap cooldown without clearing timer");
            }
        } finally {
            cfg.perkSwapCooldownTicks = prevSwap;
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void rejectionsCanceledEventsAndRateLimitsDoNotStartCooldownOrDuplicateEvents(GameTestHelper helper) throws Exception {
        List<Perk> perks = ordinarySingleRankPerks(3);
        Perk p1 = perks.get(0);
        Perk p2 = perks.get(1);
        Perk p3 = perks.get(2);

        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        int prevSwap = cfg.perkSwapCooldownTicks;
        int prevMaxActive = cfg.maxActivePerks;
        BiPredicate<Player, Perk> prevAvailable = ContentGateHooks.perkAvailable;
        Map<ResourceLocation, PerkGroup> prevGroups = snapshotGroups();
        try {
            cfg.perkSwapCooldownTicks = 600;
            ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "swap_rejections");
            SkillCapability cap = capabilityOf(player);
            unlockPerks(cap, perks);

            // 1. Invalid negative and out-of-range ranks do nothing and start no cooldown.
            dispatchToggle(player, p1, -1, true);
            dispatchToggle(player, p1, 99, true);
            if (cap.getPerkRank(p1) != 0 || cap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 0) {
                throw new GameTestAssertException("invalid rank started cooldown or mutated rank");
            }

            // 2. Class-restricted rejection starts no cooldown.
            UUID owner = player.getUUID();
            ContentGateHooks.perkAvailable = (pl, candidate) ->
                    !(pl.getUUID().equals(owner) && candidate == p1) && prevAvailable.test(pl, candidate);
            dispatchToggle(player, p1, 1, true);
            if (cap.getPerkRank(p1) != 0 || cap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 0) {
                throw new GameTestAssertException("class-restricted enable started cooldown or succeeded");
            }
            ContentGateHooks.perkAvailable = prevAvailable;

            // 3. Canceled PerkToggleEvent.Pre starts no cooldown and fires no Post.
            AtomicInteger preCalls = new AtomicInteger();
            AtomicInteger postCalls = new AtomicInteger();
            Consumer<PerkToggleEvent.Pre> canceler = ev -> {
                if (ev.getEntity().getUUID().equals(owner)) {
                    preCalls.incrementAndGet();
                    ev.setCanceled(true);
                }
            };
            Consumer<PerkToggleEvent.Post> postCounter = ev -> {
                if (ev.getEntity().getUUID().equals(owner)) postCalls.incrementAndGet();
            };
            MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PerkToggleEvent.Pre.class, canceler);
            MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PerkToggleEvent.Post.class, postCounter);
            try {
                dispatchToggle(player, p1, 1, true);
                if (preCalls.get() != 1 || postCalls.get() != 0
                        || cap.getPerkRank(p1) != 0
                        || cap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 0) {
                    throw new GameTestAssertException("canceled Pre event mutated rank, started cooldown, or fired Post");
                }
            } finally {
                MinecraftForge.EVENT_BUS.unregister(canceler);
                MinecraftForge.EVENT_BUS.unregister(postCounter);
            }

            // 4. Rate-limited second packet on the same tick is dropped before processing.
            PacketRateLimiter.clearPlayer(owner);
            dispatchToggle(player, p1, 1, false);
            cap.setCooldown(SkillCapability.COOLDOWN_PERK_SWAP, 0);
            dispatchToggle(player, p2, 1, false); // Same tick -> rate-limited
            if (cap.getPerkRank(p1) != 1 || cap.getPerkRank(p2) != 0) {
                throw new GameTestAssertException("rate limiter failed to drop rapid back-to-back TogglePerkSP");
            }

            // 5. Repeated no-op packet (1 -> 1 or 0 -> 0) fires zero Pre/Post transitions.
            AtomicInteger noopTransitions = new AtomicInteger();
            Consumer<PerkToggleEvent.Post> noopObserver = ev -> {
                if (ev.getEntity().getUUID().equals(owner)) noopTransitions.incrementAndGet();
            };
            MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PerkToggleEvent.Post.class, noopObserver);
            try {
                dispatchToggle(player, p1, 1, true);
                dispatchToggle(player, p2, 0, true);
                if (noopTransitions.get() != 0) {
                    throw new GameTestAssertException("no-op TogglePerkSP fired " + noopTransitions.get() + " Post event(s)");
                }
            } finally {
                MinecraftForge.EVENT_BUS.unregister(noopObserver);
            }

            // 6. Group cap rejection and global cap / over-budget rejection start no swap cooldown.
            cap.setCooldown(SkillCapability.COOLDOWN_PERK_SWAP, 0);
            ResourceLocation gid = new ResourceLocation(RunicSkills.MOD_ID, "test_swap_group");
            PerkGroupManager.replaceAll(Map.of(gid, new PerkGroup(gid, 1, Set.of(p1.getName(), p2.getName()), null)));
            dispatchToggle(player, p2, 1, true);
            if (cap.getPerkRank(p2) != 0 || cap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 0) {
                throw new GameTestAssertException("group-blocked enable started swap cooldown or succeeded");
            }
            PerkGroupManager.replaceAll(prevGroups);

            cfg.maxActivePerks = 1;
            dispatchToggle(player, p3, 1, true);
            if (cap.getPerkRank(p3) != 0 || cap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 0) {
                throw new GameTestAssertException("cap-reached enable started swap cooldown or succeeded");
            }

            // Over-budget freeze (2 active perks while maxActivePerks=1) also starts no swap cooldown.
            cap.setPerkRank(p2, 1);
            dispatchToggle(player, p3, 1, true);
            if (cap.getPerkRank(p3) != 0 || cap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 0) {
                throw new GameTestAssertException("over-budget enable started swap cooldown or succeeded");
            }
        } finally {
            cfg.perkSwapCooldownTicks = prevSwap;
            cfg.maxActivePerks = prevMaxActive;
            ContentGateHooks.perkAvailable = prevAvailable;
            PerkGroupManager.replaceAll(prevGroups);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void liveReloadClampsCooldownAndSaveReloadPreservesSeparatePowerDebt(GameTestHelper helper) throws Exception {
        List<Perk> perks = ordinarySingleRankPerks(2);
        Perk p1 = perks.get(0);
        Perk p2 = perks.get(1);

        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        int prevSwap = cfg.perkSwapCooldownTicks;
        try {
            cfg.perkSwapCooldownTicks = 1200;
            ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "swap_reload_persist");
            SkillCapability cap = capabilityOf(player);
            unlockPerks(cap, perks);

            dispatchToggle(player, p1, 1, true);
            if (cap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 1200) {
                throw new GameTestAssertException("expected 1200-tick swap cooldown");
            }

            // Start an independent Power cooldown debt and ensure swap reload/persistence never conflates them.
            Power trueshot = RegistryPowers.TRUESHOT.get();
            long now = helper.getLevel().getServer().getTickCount();
            PowerCooldownDebt.checkAndStart(player, trueshot, now, 2400);

            // Live reload to lower nonzero (80 ticks) clamps active swap cooldown immediately.
            cfg.perkSwapCooldownTicks = 80;
            SkillsReloadCommand.clampSwapCooldown(player, 80);
            if (cap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 80) {
                throw new GameTestAssertException("live reload to 80 did not clamp active 1200-tick swap cooldown");
            }

            // Save/reload NBT round-trip preserves remaining swap cooldown AND separate Power cooldown debt.
            CompoundTag saved = cap.serializeNBT();
            ServerPlayer reloaded = MockPlayers.connectedServerPlayer(helper, "swap_reloaded");
            SkillCapability restored = capabilityOf(reloaded);
            restored.deserializeNBT(saved);
            if (restored.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 80) {
                throw new GameTestAssertException("swap cooldown did not survive save/reload NBT round-trip");
            }
            if (PowerCooldownDebt.remaining(reloaded, trueshot, helper.getLevel().getServer().getTickCount()) <= 0L) {
                throw new GameTestAssertException("Power cooldown debt was lost alongside swap cooldown");
            }

            // Live reload to 0 clears active swap cooldown immediately and permits equipping p2,
            // while Power cooldown debt remains intact.
            cfg.perkSwapCooldownTicks = 0;
            SkillsReloadCommand.clampSwapCooldown(reloaded, 0);
            if (restored.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP) != 0) {
                throw new GameTestAssertException("live reload to 0 did not clear swap cooldown");
            }
            unlockPerks(restored, perks);
            dispatchToggle(reloaded, p2, 1, true);
            if (restored.getPerkRank(p2) != 1) {
                throw new GameTestAssertException("enable after live reload to 0 was still blocked");
            }
            if (PowerCooldownDebt.remaining(reloaded, trueshot, helper.getLevel().getServer().getTickCount()) <= 0L) {
                throw new GameTestAssertException("clearing swap cooldown altered independent Power cooldown debt");
            }
        } finally {
            cfg.perkSwapCooldownTicks = prevSwap;
        }
        helper.succeed();
    }

    // -- helpers -------------------------------------------------------------------------------

    private static List<Perk> ordinarySingleRankPerks(int count) {
        int cap = HandlerCommonConfig.HANDLER.instance().skillMaxLevel;
        List<Perk> result = new ArrayList<>(count);
        for (Perk perk : RegistryPerks.getCachedValues()) {
            if (RunicSkills.MOD_ID.equals(perk.getMod())
                    && perk.getMaxRank() == 1
                    && perk.requiredLevel >= 1
                    && perk.requiredLevel <= cap
                    && !RegistryPerks.isDisabled(perk)) {
                result.add(perk);
                if (result.size() == count) return result;
            }
        }
        throw new GameTestAssertException("fewer than " + count + " ordinary single-rank perks registered");
    }

    private static Perk multiRankPerkOrNull() {
        int cap = HandlerCommonConfig.HANDLER.instance().skillMaxLevel;
        for (Perk perk : RegistryPerks.getCachedValues()) {
            if (RunicSkills.MOD_ID.equals(perk.getMod())
                    && !"pack_mule".equals(perk.getName())
                    && perk.getMaxRank() >= 2
                    && perk.getLevelForRank(2) >= 1
                    && perk.getLevelForRank(2) <= cap
                    && !RegistryPerks.isDisabled(perk)) {
                return perk;
            }
        }
        Perk packMule = RegistryPerks.getPerk("pack_mule");
        if (packMule != null && packMule.getMaxRank() >= 2 && !RegistryPerks.isDisabled(packMule)) {
            return packMule;
        }
        return null;
    }

    private static void unlockPerks(SkillCapability cap, List<Perk> perks) {
        for (Perk p : perks) {
            int current = cap.getSkillLevel(p.getSkill());
            if (current < p.requiredLevel) {
                cap.setSkillLevel(p.getSkill(), p.requiredLevel);
            }
        }
    }

    private static SkillCapability capabilityOf(ServerPlayer player) {
        SkillCapability cap = SkillCapability.get(player);
        if (cap == null) throw new GameTestAssertException("player has no skill capability");
        return cap;
    }

    private static Map<ResourceLocation, PerkGroup> snapshotGroups() {
        Map<ResourceLocation, PerkGroup> copy = new LinkedHashMap<>();
        for (PerkGroup g : PerkGroupManager.all()) copy.put(g.id(), g);
        return copy;
    }

    private static void dispatchToggle(ServerPlayer player, Perk perk, int targetRank, boolean resetRateLimit)
            throws ReflectiveOperationException {
        if (resetRateLimit) {
            PacketRateLimiter.clearPlayer(player.getUUID());
        }
        player.connection.connection.setListener(player.connection);
        var constructor = NetworkEvent.Context.class.getDeclaredConstructor(
                net.minecraft.network.Connection.class, NetworkDirection.class, int.class);
        constructor.setAccessible(true);
        NetworkEvent.Context context = constructor.newInstance(
                player.connection.connection, NetworkDirection.PLAY_TO_SERVER, 0);
        new TogglePerkSP(perk, targetRank).handle(() -> context);
    }
}
