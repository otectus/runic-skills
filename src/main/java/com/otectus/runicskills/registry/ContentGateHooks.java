package com.otectus.runicskills.registry;

import com.otectus.runicskills.common.progression.SkillCapHooks;
import com.otectus.runicskills.common.util.LogOnce;
import com.otectus.runicskills.registry.perks.Perk;
import com.otectus.runicskills.registry.powers.Power;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.function.BiPredicate;

/**
 * Who may see and use a given Perk or Power, as decided by an addon.
 *
 * <p>Every Perk and Power used to be available to every player; the only gates were skill levels,
 * configuration and optional-mod presence. A class layer (RunicClasses) registers Perks and Powers
 * that belong to one class, which its members can earn and nobody else can see. Those entries live
 * in this mod's registries like any other, so the class rule has to be asked wherever availability
 * is decided: the Skills screen's perk list, the toggle packet, {@link Perk#isEnabled}, the Powers
 * screen's pools, and {@code PowerEligibility.evaluateActive} — which every equip and every proc
 * already goes through.
 *
 * <p>Same shape as {@code ProgressionHooks}: volatile predicates with permissive defaults, replaced
 * by the addon at construction, so this mod never names it. The perk predicate is consulted from
 * {@link Perk#isEnabled}, which runs on the order of a hundred times per melee hit, so an installed
 * predicate must answer for an ordinary perk in O(1) — RunicClasses does one hash lookup.
 *
 * <p>A predicate that throws is reported once and treated as allowing: refusing every perk in the
 * game because an addon is broken would be far worse than a class perk briefly showing to a
 * non-member.
 */
public final class ContentGateHooks {

    private ContentGateHooks() {}

    /** Whether this player may see, enable and benefit from this perk. */
    public static volatile BiPredicate<Player, Perk> perkAvailable = (player, perk) -> true;

    /** Whether this player may see, equip and benefit from this Power. */
    public static volatile BiPredicate<Player, Power> powerAvailable = (player, power) -> true;

    public static boolean perkAvailable(@Nullable Player player, @Nullable Perk perk) {
        if (player == null || perk == null) return true;
        try {
            return perkAvailable.test(player, perk);
        } catch (RuntimeException | LinkageError t) {
            LogOnce.errorOnce("content-gate-perk",
                    "Runic Skills perk availability hook failed; perks are being treated as available.", t);
            return true;
        }
    }

    /** {@link #perkAvailable(Player, Perk)} for the local player; true when there is none. */
    public static boolean perkAvailableLocally(@Nullable Perk perk) {
        return perkAvailable(localPlayer(), perk);
    }

    public static boolean powerAvailable(@Nullable Player player, @Nullable Power power) {
        if (player == null || power == null) return true;
        try {
            return powerAvailable.test(player, power);
        } catch (RuntimeException | LinkageError t) {
            LogOnce.errorOnce("content-gate-power",
                    "Runic Skills Power availability hook failed; Powers are being treated as available.", t);
            return true;
        }
    }

    /** {@link #powerAvailable(Player, Power)} for the local player; true when there is none. */
    public static boolean powerAvailableLocally(@Nullable Power power) {
        return powerAvailable(localPlayer(), power);
    }

    @Nullable
    private static Player localPlayer() {
        try {
            return SkillCapHooks.localPlayer.get();
        } catch (RuntimeException | LinkageError t) {
            return null;
        }
    }
}
