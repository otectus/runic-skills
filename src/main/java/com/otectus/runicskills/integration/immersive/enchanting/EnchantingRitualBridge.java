package com.otectus.runicskills.integration.immersive.enchanting;

import com.otectus.immersiveenchanting.api.ApplyResult;
import com.otectus.immersiveenchanting.api.RitualSessionView;
import com.otectus.immersiveenchanting.api.event.RitualPlanEvent;
import com.otectus.immersiveenchanting.api.event.RitualResultEvent;
import com.otectus.immersiveenchanting.ritual.OutcomeBand;
import com.otectus.runicskills.common.actions.EnchantingLoreOutcome;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.immersive.ImmersivePerks;
import com.otectus.runicskills.integration.immersive.ImmersivePowers;
import com.otectus.runicskills.integration.immersive.ImmersiveSeams;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.perks.Perk;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Runic Skills around an Immersive Enchanting ritual.
 *
 * <p><b>Planning.</b> Attuned Hands and the Runebinder's Focus window ease the complexity through the
 * plan event's own multiplier, for previews and real rituals alike so the gauge tells the truth; the
 * ritual tier gate then refuses an offer the player's Magic is not ready for.
 *
 * <p><b>Resolving.</b> Steadfast Binding turns a Frayed result back into the full plan (a subset of
 * the plan at equal levels is exactly what {@code Pre.setResolved} permits), Thrifty Ritual refunds a
 * share of what a failure charged, and — the reason this bridge exists at all — the four Enchanting
 * Lore perks run on {@code Post}. The ritual adapter mirrors {@code EnchantmentMenu#clickMenuButton}
 * instead of calling it, so the mixin that pays those perks on a vanilla table never sees a ritual.
 */
public final class EnchantingRitualBridge {
    /** Runebinder's Focus: complexity of the next ritual while the window is open. */
    static final double FOCUS_MULTIPLIER = 0.8;

    @SubscribeEvent
    public void onPlan(RitualPlanEvent event) {
        if (!EnchantingBootstrap.enabled()) return;
        ServerPlayer player = event.getPlayer();
        if (player == null || player instanceof FakePlayer) return;
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();

        if (cfg.immersiveRitualTierGates && ImmersiveSeams.available(ImmersiveSeams.Seam.ENCHANTING_PLAN_DENIAL)) {
            RitualTierGate.apply(event, player, cfg);
            if (RitualTierGate.denied(event)) return;
        }

        double multiplier = 1.0;
        int rank = ImmersivePerks.rank(RegistryPerks.IME_ATTUNED_HANDS, player);
        if (rank > 0) multiplier *= Math.max(0.25, 1.0 - rank * cfg.imeAttunedHandsPercentPerRank / 100.0);
        boolean focus = ImmersivePowers.windowOpen(player, RegistryPowers.IME_RUNEBINDERS_FOCUS);
        if (focus) multiplier *= FOCUS_MULTIPLIER;
        if (multiplier != 1.0) event.setDifficultyMultiplier(event.getDifficultyMultiplier() * multiplier);
        // A preview only looks; the window is spent by the ritual that actually begins.
        if (focus && !event.isPreview()) ImmersivePowers.spendWindow(player, RegistryPowers.IME_RUNEBINDERS_FOCUS);
    }

    @SubscribeEvent
    public void onPre(RitualResultEvent.Pre event) {
        if (!EnchantingBootstrap.enabled() || event.getBand() != OutcomeBand.FRAYED) return;
        ServerPlayer player = event.getPlayer();
        if (player == null || !ImmersivePerks.enabled(RegistryPerks.IME_STEADFAST_BINDING, player)) return;
        SkillCapability capability = SkillCapability.get(player);
        Perk perk = RegistryPerks.IME_STEADFAST_BINDING.get();
        if (capability == null || capability.getCooldown(perk) > 0) return;
        if (event.setResolved(event.getPlanned())) {
            capability.setCooldown(perk, HandlerCommonConfig.HANDLER.instance().imeSteadfastBindingCooldownSeconds * 20);
        }
    }

    @SubscribeEvent
    public void onPost(RitualResultEvent.Post event) {
        if (!EnchantingBootstrap.enabled()) return;
        ServerPlayer player = event.getPlayer();
        ApplyResult result = event.getApplyResult();
        if (player == null || player instanceof FakePlayer || result == null || !result.applied()) return;
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();

        if (event.getBand().isFailure() || event.getApplied().isEmpty()) {
            if (ImmersivePerks.enabled(RegistryPerks.IME_THRIFTY_RITUAL, player)) refund(player, result, cfg.imeThriftyRitualPercent / 100.0);
            return;
        }
        // The re-homed Enchanting Lore perks: what the vanilla mixin pays after clickMenuButton.
        EnchantingLoreOutcome.lapisConservation(player, result.lapisCharged());
        EnchantingLoreOutcome.elderKnowledge(player, result.xpLevelsCharged());
        ItemStack live = liveResult(player, event.getSession());
        if (!live.isEmpty()) EnchantingLoreOutcome.improveResult(player, live);

        if (event.getBand() == OutcomeBand.PERFECT && ImmersivePowers.active(player, RegistryPowers.IME_RUNEBINDERS_FOCUS)) {
            ImmersivePowers.openWindow(player, RegistryPowers.IME_RUNEBINDERS_FOCUS);
        }
    }

    /** Thrifty Ritual: a share of the levels, points and lapis a failure charged comes back. */
    static void refund(ServerPlayer player, ApplyResult result, double share) {
        if (share <= 0 || player.getAbilities().instabuild) return;
        int levels = (int) Math.floor(result.xpLevelsCharged() * share);
        if (levels > 0) player.giveExperienceLevels(levels);
        int points = (int) Math.floor(result.xpPointsCharged() * share);
        if (points > 0) player.giveExperiencePoints(points);
        int lapis = (int) Math.floor(result.lapisCharged() * share);
        if (lapis > 0) {
            ItemStack stack = new ItemStack(Items.LAPIS_LAZULI, lapis);
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
    }

    /** The enchanted item as it sits in the table, if the player still has that menu open. */
    static ItemStack liveResult(ServerPlayer player, RitualSessionView session) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu == null || session == null || menu.containerId != session.containerId() || menu.slots.isEmpty()) return ItemStack.EMPTY;
        return menu.getSlot(0).getItem();
    }
}
