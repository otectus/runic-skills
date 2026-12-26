package com.otectus.runicskills.common.combat;

import com.otectus.runicskills.common.actions.RunicActionContext;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.integration.lock.LockAction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.function.BiPredicate;

/**
 * Neutral bridge between common combat/power handlers and optional animation-driven combat mods
 * (such as Epic Fight), without referencing any third-party classes from common code.
 *
 * <p>Solves two problems inherent to multi-tick collider sweeps and dual-wield animations:
 * <ol>
 *   <li><b>Actual attacking implement resolution</b>: offhand strikes and mid-animation hotbar
 *       swaps do not correspond to {@link Player#getMainHandItem()} alone.</li>
 *   <li><b>Primary per-swing proc deduplication</b>: a single animation attack phase can strike
 *       multiple targets across several server ticks, calling {@code Player#attack(Entity)} once
 *       per target. True per-target damage modifiers apply once per struck target, whereas primary
 *       per-swing procs (Limit Breaker, Cleave splash emission, Chain Lightning, Arcane Riposte,
 *       Imbued Rhythm alternation) claim once per attack phase.</li>
 * </ol>
 */
public final class ForeignCombatHooks {

    public interface CombatBridge {
        boolean isActive();

        boolean isForeignMeleeSource(@Nullable DamageSource source);

        @Nullable
        ItemStack resolveUsedStack(Player player, @Nullable DamageSource source);

        boolean claimPrimarySwing(Player player, @Nullable DamageSource source, String effectKey);

        boolean isInForeignAttack(Player player);

        boolean claimCurrentPlayerSwing(Player player, String effectKey);
    }

    @FunctionalInterface
    public interface ExtraStackGate {
        boolean isAllowed(Player player, ItemStack stack, boolean notify);
    }

    private static volatile CombatBridge bridge;
    private static volatile ExtraStackGate extraStackGate;

    private ForeignCombatHooks() {
    }

    public static void installBridge(@Nullable CombatBridge newBridge) {
        bridge = newBridge;
    }

    @Nullable
    public static CombatBridge bridge() {
        return bridge;
    }

    /** Optional stack gate (e.g. Apotheosis affix rarity check) consulted without linking optional classes. */
    public static void installExtraStackGate(@Nullable ExtraStackGate gate) {
        extraStackGate = gate;
    }

    public static boolean checkExtraStackGate(Player player, ItemStack stack, boolean notify) {
        if (player == null || stack == null || stack.isEmpty()) return true;
        ExtraStackGate gate = extraStackGate;
        return gate == null || gate.isAllowed(player, stack, notify);
    }

    public static boolean isForeignMelee(@Nullable DamageSource source) {
        CombatBridge b = bridge;
        return b != null && b.isActive() && b.isForeignMeleeSource(source);
    }

    /**
     * Resolves the {@link ItemStack} actually used for an outgoing melee hit, falling back to
     * {@link Player#getMainHandItem()} when no foreign combat source overrides it.
     */
    public static ItemStack resolveAttackingStack(Player player, @Nullable DamageSource source) {
        if (player == null) return ItemStack.EMPTY;
        CombatBridge b = bridge;
        if (b != null && b.isActive() && source != null) {
            ItemStack used = b.resolveUsedStack(player, source);
            if (used != null && !used.isEmpty()) {
                return used;
            }
        }
        ItemStack main = player.getMainHandItem();
        return main != null ? main : ItemStack.EMPTY;
    }

    /**
     * Damage-time lock backstop for {@code CombatEventHandler#onLivingAttackLockGate}.
     *
     * <p>Checks the resolved attacking implement (covering offhand dual-wield hits). When a foreign
     * animation-driven hit's recorded implement is neither the current mainhand nor the current
     * offhand item — indicating a mid-animation hotbar swap — also validates the current mainhand
     * stack so swapping into a locked high-damage weapon mid-swing cannot bypass item requirements.
     */
    public static boolean isAttackLocked(SkillCapability provider, Player player,
                                         @Nullable DamageSource source, LockAction action) {
        if (provider == null || player == null) return false;
        ItemStack attacking = resolveAttackingStack(player, source);
        if (!isStackAllowedSilent(provider, player, attacking, action)) {
            return true;
        }
        if (isForeignMelee(source)) {
            ItemStack main = player.getMainHandItem();
            ItemStack off = player.getOffhandItem();
            if (attacking != main && attacking != off && !isStackAllowedSilent(provider, player, main, action)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isStackAllowedSilent(SkillCapability provider, Player player,
                                                ItemStack stack, LockAction action) {
        if (stack == null || stack.isEmpty()) return true;
        if (!provider.canUseItemSilent(player, stack, action)) {
            return false;
        }
        return checkExtraStackGate(player, stack, false);
    }

    /**
     * Claims a once-per-swing primary effect during a damage event. Returns {@code true} on the
     * first target hit by the swing/phase and {@code false} on subsequent targets of the same sweep.
     */
    public static boolean claimPrimarySwingEffect(Player player, @Nullable DamageSource source, String effectKey) {
        if (player == null || effectKey == null) return false;
        CombatBridge b = bridge;
        if (b != null && b.isActive() && b.isForeignMeleeSource(source)) {
            return b.claimPrimarySwing(player, source, effectKey);
        }
        RunicActionContext.Frame frame = RunicActionContext.current();
        if (frame.actor() != null && frame.actor().equals(player.getUUID())) {
            return RunicActionContext.claim("combat:" + effectKey);
        }
        return true;
    }

    /**
     * Claims a once-per-swing primary effect inside {@code AttackEntityEvent}, where no
     * {@link DamageSource} argument is supplied by the event.
     */
    public static boolean claimAttackEntityEffect(Player player, String effectKey) {
        if (player == null || effectKey == null) return false;
        CombatBridge b = bridge;
        if (b != null && b.isActive() && b.isInForeignAttack(player)) {
            return b.claimCurrentPlayerSwing(player, effectKey);
        }
        RunicActionContext.Frame frame = RunicActionContext.current();
        if (frame.actor() != null && frame.actor().equals(player.getUUID())) {
            return RunicActionContext.claim("combat:" + effectKey);
        }
        return true;
    }
}
