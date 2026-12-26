package com.otectus.runicskills.integration.epicfight;

import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.combat.ForeignCombatHooks;
import com.otectus.runicskills.common.combat.TwoHandedWielding;
import com.otectus.runicskills.integration.EpicFightCompatibilityStatus;
import com.otectus.runicskills.integration.EpicFightPresence;
import com.otectus.runicskills.integration.lock.LockAction;
import com.otectus.runicskills.registry.events.PerkEffectsHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import yesman.epicfight.skill.SkillCategories;
import yesman.epicfight.skill.SkillCategory;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.capabilities.item.CapabilityItem;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;
import yesman.epicfight.world.entity.eventlistener.AttackEndEvent;
import yesman.epicfight.world.entity.eventlistener.AttackPhaseEndEvent;
import yesman.epicfight.world.entity.eventlistener.BasicAttackEvent;
import yesman.epicfight.world.entity.eventlistener.DodgeSuccessEvent;
import yesman.epicfight.world.entity.eventlistener.PlayerEventListener;
import yesman.epicfight.world.entity.eventlistener.SkillCastEvent;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Forge 1.20.1 Epic Fight (20.15.5) interoperability adapter.
 *
 * <p>Loaded reflectively by {@code RunicSkills#tryLoadIntegration} only when
 * {@link EpicFightPresence#isSupported()} is true. Confines all {@code yesman.epicfight} references
 * to {@code integration/epicfight/}.
 */
public final class EpicFightBootstrap implements ForeignCombatHooks.CombatBridge {

    private static final UUID SKILL_CAST_LISTENER_ID =
            UUID.nameUUIDFromBytes("runicskills:epicfight:skill_cast".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final UUID BASIC_ATTACK_LISTENER_ID =
            UUID.nameUUIDFromBytes("runicskills:epicfight:basic_attack".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final UUID DODGE_SUCCESS_LISTENER_ID =
            UUID.nameUUIDFromBytes("runicskills:epicfight:dodge_success".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final UUID ATTACK_PHASE_END_LISTENER_ID =
            UUID.nameUUIDFromBytes("runicskills:epicfight:attack_phase_end".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final UUID ATTACK_END_LISTENER_ID =
            UUID.nameUUIDFromBytes("runicskills:epicfight:attack_end".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    /** Max ticks an attack phase sweep state stays valid without an explicit phase-end callback. */
    private static final long SWEEP_SAFETY_TTL_TICKS = 60L;
    private static final int MAX_SWEEP_CLAIMS = 32;

    private static final class SweepPhaseState {
        @Nullable Object animationIdentity;
        long startedTick;
        boolean open;
        final Set<String> claims = new HashSet<>(8);

        synchronized void reset(@Nullable Object anim, long now) {
            this.animationIdentity = anim;
            this.startedTick = now;
            this.open = true;
            this.claims.clear();
        }

        synchronized void closePhase() {
            this.animationIdentity = null;
            this.open = false;
            this.claims.clear();
        }

        synchronized boolean claim(@Nullable Object anim, long now, String key) {
            if (!this.open || now - this.startedTick > SWEEP_SAFETY_TTL_TICKS
                    || (anim != null && this.animationIdentity != null && anim != this.animationIdentity)) {
                reset(anim, now);
            } else if (this.animationIdentity == null && anim != null) {
                this.animationIdentity = anim;
            }
            if (this.claims.size() >= MAX_SWEEP_CLAIMS) {
                return false;
            }
            return this.claims.add(key);
        }

        synchronized boolean isActiveAt(long now) {
            return this.open && now - this.startedTick <= SWEEP_SAFETY_TTL_TICKS;
        }
    }

    private static final Map<UUID, SweepPhaseState> ACTIVE_SWEEPS = new ConcurrentHashMap<>();

    public EpicFightBootstrap() {
        ForeignCombatHooks.installBridge(this);
        EpicFightCompatibilityStatus.markInstalled();
    }

    @Override
    public boolean isActive() {
        return EpicFightPresence.isActive();
    }

    @Override
    public boolean isForeignMeleeSource(@Nullable DamageSource source) {
        return source instanceof EpicFightDamageSource;
    }

    @Override
    @Nullable
    public ItemStack resolveUsedStack(Player player, @Nullable DamageSource source) {
        if (source instanceof EpicFightDamageSource efSource) {
            ItemStack used = efSource.getUsedItem();
            if (used != null && !used.isEmpty()) {
                return used;
            }
        }
        return null;
    }

    @Override
    public boolean claimPrimarySwing(Player player, @Nullable DamageSource source, String effectKey) {
        if (player == null || effectKey == null) return false;
        Object anim = source instanceof EpicFightDamageSource efSource ? efSource.getAnimation() : null;
        long now = player.level().getGameTime();
        SweepPhaseState state = ACTIVE_SWEEPS.computeIfAbsent(player.getUUID(), k -> new SweepPhaseState());
        return state.claim(anim, now, effectKey);
    }

    @Override
    public boolean isInForeignAttack(Player player) {
        if (player == null) return false;
        if (player instanceof ServerPlayer sp) {
            ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(sp, ServerPlayerPatch.class);
            if (patch != null && patch.isEpicFightMode()) {
                return true;
            }
        }
        SweepPhaseState state = ACTIVE_SWEEPS.get(player.getUUID());
        return state != null && state.isActiveAt(player.level().getGameTime());
    }

    @Override
    public boolean claimCurrentPlayerSwing(Player player, String effectKey) {
        if (player == null || effectKey == null) return false;
        long now = player.level().getGameTime();
        SweepPhaseState state = ACTIVE_SWEEPS.computeIfAbsent(player.getUUID(), k -> new SweepPhaseState());
        return state.claim(null, now, effectKey);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getEntity() instanceof ServerPlayer serverPlayer && !(serverPlayer instanceof FakePlayer)) {
            attachListeners(serverPlayer);
        }
    }

    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer && !(serverPlayer instanceof FakePlayer)) {
            attachListeners(serverPlayer);
        }
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        ACTIVE_SWEEPS.remove(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer serverPlayer && !(serverPlayer instanceof FakePlayer)) {
            attachListeners(serverPlayer);
        }
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        ACTIVE_SWEEPS.remove(id);
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            detachListeners(serverPlayer);
        }
    }

    @SubscribeEvent
    public void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        ACTIVE_SWEEPS.remove(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer serverPlayer && !(serverPlayer instanceof FakePlayer)) {
            attachListeners(serverPlayer);
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        ACTIVE_SWEEPS.clear();
    }

    /** Idempotently attaches Runic's server-side Epic Fight listeners to {@code serverPlayer}. */
    public static void attachListeners(ServerPlayer serverPlayer) {
        ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(serverPlayer, ServerPlayerPatch.class);
        if (patch == null) return;
        PlayerEventListener listener = patch.getEventListener();
        if (listener == null) return;
        listener.addEventListener(PlayerEventListener.EventType.SKILL_CAST_EVENT,
                SKILL_CAST_LISTENER_ID, EpicFightBootstrap::handleSkillCast);
        listener.addEventListener(PlayerEventListener.EventType.BASIC_ATTACK_EVENT,
                BASIC_ATTACK_LISTENER_ID, EpicFightBootstrap::handleBasicAttack);
        listener.addEventListener(PlayerEventListener.EventType.DODGE_SUCCESS_EVENT,
                DODGE_SUCCESS_LISTENER_ID, EpicFightBootstrap::handleDodgeSuccess);
        listener.addEventListener(PlayerEventListener.EventType.ATTACK_PHASE_END_EVENT,
                ATTACK_PHASE_END_LISTENER_ID, EpicFightBootstrap::handleAttackPhaseEnd);
        listener.addEventListener(PlayerEventListener.EventType.ATTACK_ANIMATION_END_EVENT,
                ATTACK_END_LISTENER_ID, EpicFightBootstrap::handleAttackEnd);
    }

    private static void detachListeners(ServerPlayer serverPlayer) {
        ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(serverPlayer, ServerPlayerPatch.class);
        if (patch == null || patch.getEventListener() == null) return;
        PlayerEventListener listener = patch.getEventListener();
        listener.removeListener(PlayerEventListener.EventType.SKILL_CAST_EVENT, SKILL_CAST_LISTENER_ID);
        listener.removeListener(PlayerEventListener.EventType.BASIC_ATTACK_EVENT, BASIC_ATTACK_LISTENER_ID);
        listener.removeListener(PlayerEventListener.EventType.DODGE_SUCCESS_EVENT, DODGE_SUCCESS_LISTENER_ID);
        listener.removeListener(PlayerEventListener.EventType.ATTACK_PHASE_END_EVENT, ATTACK_PHASE_END_LISTENER_ID);
        listener.removeListener(PlayerEventListener.EventType.ATTACK_ANIMATION_END_EVENT, ATTACK_END_LISTENER_ID);
    }

    private static void handleBasicAttack(BasicAttackEvent event) {
        if (!EpicFightPresence.isActive() || event.isCanceled()) return;
        ServerPlayerPatch patch = event.getPlayerPatch();
        ServerPlayer player = patch == null ? null : patch.getOriginal();
        if (player == null) return;
        if (player.isCreative() || player.isSpectator() || player instanceof FakePlayer) return;

        if (!areCombatImplementsAllowed(player, patch, LockAction.ATTACK)) {
            event.setCanceled(true);
            return;
        }
        beginNewSweepPhase(player);
    }

    private static void handleSkillCast(SkillCastEvent event) {
        if (!EpicFightPresence.isActive() || event.isCanceled()) return;
        if (!(event.getPlayerPatch() instanceof ServerPlayerPatch patch)) return;
        ServerPlayer player = patch.getOriginal();
        if (player == null) return;
        if (player.isCreative() || player.isSpectator() || player instanceof FakePlayer) return;

        SkillContainer container = event.getSkillContainer();
        if (container == null || container.getSkill() == null) return;
        SkillCategory category = container.getSkill().getCategory();

        if (category == SkillCategories.BASIC_ATTACK || category == SkillCategories.WEAPON_INNATE) {
            if (!areCombatImplementsAllowed(player, patch, LockAction.ATTACK)) {
                event.setSkillExecutable(false);
                event.setCanceled(true);
                return;
            }
            beginNewSweepPhase(player);
        } else if (category == SkillCategories.GUARD) {
            if (!isGuardImplementAllowed(player, patch)) {
                event.setSkillExecutable(false);
                event.setCanceled(true);
            }
        }
    }

    private static void handleDodgeSuccess(DodgeSuccessEvent event) {
        if (!EpicFightPresence.isActive() || event.isCanceled()) return;
        ServerPlayerPatch patch = event.getPlayerPatch();
        ServerPlayer player = patch == null ? null : patch.getOriginal();
        if (player == null) return;
        if (player instanceof FakePlayer) return;
        PerkEffectsHandler.recordExternalDodge(player);
    }

    private static void handleAttackPhaseEnd(AttackPhaseEndEvent event) {
        ServerPlayerPatch patch = event.getPlayerPatch();
        if (patch != null && patch.getOriginal() != null) {
            closeSweepPhase(patch.getOriginal().getUUID());
        }
    }

    private static void handleAttackEnd(AttackEndEvent event) {
        ServerPlayerPatch patch = event.getPlayerPatch();
        if (patch != null && patch.getOriginal() != null) {
            closeSweepPhase(patch.getOriginal().getUUID());
        }
    }

    private static void beginNewSweepPhase(ServerPlayer player) {
        ACTIVE_SWEEPS.computeIfAbsent(player.getUUID(), k -> new SweepPhaseState())
                .reset(null, player.level().getGameTime());
    }

    private static void closeSweepPhase(UUID playerId) {
        SweepPhaseState state = ACTIVE_SWEEPS.get(playerId);
        if (state != null) {
            state.closePhase();
        }
    }

    private static boolean areCombatImplementsAllowed(ServerPlayer player, ServerPlayerPatch patch, LockAction action) {
        SkillCapability cap = SkillCapability.get(player);
        if (cap == null) return true;

        ItemStack mainHand = player.getMainHandItem();
        if (!checkSingleImplement(cap, player, mainHand, action)) {
            return false;
        }
        CapabilityItem mainCap = EpicFightCapabilities.getItemStackCapability(mainHand);
        boolean dualWield = mainCap != null && !mainCap.isEmpty() && mainCap.checkOffhandValid(patch);
        if (dualWield) {
            ItemStack offHand = player.getOffhandItem();
            if (!offHand.isEmpty() && !TwoHandedWielding.isBlockable(offHand)
                    && !checkSingleImplement(cap, player, offHand, action)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isGuardImplementAllowed(ServerPlayer player, ServerPlayerPatch patch) {
        SkillCapability cap = SkillCapability.get(player);
        if (cap == null) return true;

        ItemStack offHand = player.getOffhandItem();
        if (!offHand.isEmpty() && TwoHandedWielding.isBlockable(offHand)) {
            return checkSingleImplement(cap, player, offHand, LockAction.USE);
        }
        return areCombatImplementsAllowed(player, patch, LockAction.USE);
    }

    private static boolean checkSingleImplement(SkillCapability cap, ServerPlayer player,
                                                ItemStack stack, LockAction action) {
        if (stack == null || stack.isEmpty()) return true;
        if (!cap.canUseItem(player, stack, action)) {
            return false;
        }
        return ForeignCombatHooks.checkExtraStackGate(player, stack, true);
    }
}
