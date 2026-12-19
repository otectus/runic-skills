package com.otectus.runicskills.integration.tconstruct;

import com.otectus.runicskills.common.actions.RunicActionContext;
import com.otectus.runicskills.common.durability.WearAvoidance;
import com.otectus.runicskills.integration.tconstruct.addons.TcAddonHooks;
import com.otectus.runicskills.integration.tconstruct.addons.TinkersJewelryAdapter;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * The Runic wear stage on a native tool, as the two wear mixins call it.
 *
 * <p>{@code MixToolDamageUtil} (3.11) and {@code MixToolDamageUtil312} (3.12) redirect the same
 * {@code directDamage} call out of two differently shaped {@code damage} methods — see
 * {@link TConstructProfile} for why there are two — and the policy behind them has to be one
 * policy, or the two lines would answer "what does Precision Tools do" differently. So each mixin
 * is a single forwarding line and the decision is made here, once.
 *
 * <p><b>The rules, unchanged from when they lived in the 3.11 mixin.</b>
 *
 * <ul>
 *   <li><b>After native modifiers, before the ordinary loss is written.</b> The seam is the call
 *       from {@code damage} into {@code directDamage}, which runs after the whole
 *       {@code TOOL_DAMAGE} hook chain has reduced or refused the amount. Spec §5.2 names that
 *       point. Callers that bypass {@code damage} on purpose — a modifier paying for an ability,
 *       a tank converting durability into a resource — reach {@code directDamage} directly and are
 *       never seen here, which is the difference between reducing wear and making abilities free.</li>
 *   <li><b>An unidentified origin gets native behaviour.</b> Neither line tells this seam what
 *       the player was doing (3.12's {@code ModifierId} cause names a modifier, not an action), so
 *       the only honest signal is {@link RunicActionContext}, opened by the seams that know: a block
 *       break, a melee swing, a native launch. Without a positively identified ordinary use by this
 *       exact player the native amount is forwarded untouched.</li>
 *   <li><b>One sum, one cap.</b> {@link WearAvoidance#reduce} is the same arithmetic the vanilla
 *       seam uses, so Precision Tools' {@code X/(100+X)} conversion, Lucky Break and the installed
 *       Tinkers' contributors land in one probability under one 90% ceiling on both kinds of tool.</li>
 * </ul>
 */
public final class TConstructWearBridge {

    private TConstructWearBridge() {
    }

    /**
     * How many of {@code amount} points this wear actually spends.
     *
     * @param amount the points the native hook chain settled on
     * @param entity whoever is wearing the tool; anything but a server player is forwarded as is
     * @param stack  the stack being worn, or empty when the caller did not say — then the main hand
     * @return a value within {@code [0, amount]}
     */
    public static int ordinaryWear(int amount, LivingEntity entity, ItemStack stack) {
        if (!(entity instanceof ServerPlayer player)) return amount;
        ItemStack subject = stack == null || stack.isEmpty() ? player.getMainHandItem() : stack;
        if (TcAddonHooks.inDeathResolution(player)) {
            return TinkersJewelryAdapter.reduceDeathWear(player, subject, amount);
        }
        if (RunicActionContext.isOrdinaryUseBy(player.getUUID())) {
            return WearAvoidance.reduce(player, subject, amount, player.getRandom());
        }
        return amount;
    }
}
