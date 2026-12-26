package com.otectus.runicskills.registry.availability;

import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.quests.RunicQuestBridge;
import com.otectus.runicskills.network.packet.client.SyncSkillCapabilityCP;
import com.otectus.runicskills.registry.RegistryAttributes;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.perks.Perk;
import com.otectus.runicskills.registry.perks.PerkGroupManager;
import com.otectus.runicskills.registry.powers.Power;
import com.otectus.runicskills.registry.powers.PowerEligibility;
import com.otectus.runicskills.registry.powers.PowerTier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * Brings a player's selections in line with what this server can run.
 *
 * <p>The policy is suspend and restore, not refund. A perk costs budget and a Power costs a slot and
 * points only while it works, so taking one out of play already returns everything it cost. Its rank
 * or its place in the loadout is remembered under its id. Nothing is ever paid out, so removing and
 * reinstalling a mod cannot be repeated for profit.
 *
 * <p>When the feature works again it returns, but only within the limits that apply now: the perk
 * budget, the perk groups, the Power slots and the Power Points. Whatever has no room stays suspended until the player
 * makes room and selects it, or until the next login or reload. Running this twice changes nothing
 * the second time.
 *
 * <p>Passives need no entry here. Their level is kept and has no effect while the passive is
 * unavailable, and it never counted against anything else.
 */
public final class FeatureReconciler {

    /** What one pass changed, by feature name key. */
    public record Report(List<String> suspended, List<String> resumed) {

        public boolean changed() {
            return !suspended.isEmpty() || !resumed.isEmpty();
        }
    }

    private FeatureReconciler() {
    }

    /** One pass over a player's data. Pure bookkeeping: sends and applies nothing. */
    public static Report reconcile(SkillCapability capability) {
        List<String> suspended = new ArrayList<>();
        List<String> resumed = new ArrayList<>();

        for (Perk perk : RegistryPerks.getCachedValues()) {
            if (capability.isPerkActive(perk) && !Availability.of(perk).usable() && capability.suspendPerk(perk)) {
                suspended.add(perk.getKey());
            }
        }
        for (PowerTier tier : PowerTier.values()) {
            for (String id : List.copyOf(capability.getEquippedPowers(tier))) {
                Power power = RegistryPowers.getPower(id);
                if (power == null) {
                    // Its mod is gone, so its name is too. The id waits in case the mod comes back.
                    capability.suspendUnknownPower(id);
                } else if (!Availability.of(power).usable() && capability.suspendPower(power)) {
                    suspended.add(power.getKey());
                }
            }
        }

        // In id order, so the same save always restores the same perks when there is not room for all.
        for (String id : List.copyOf(capability.suspendedPerks)) {
            Perk perk = RegistryPerks.getPerk(id);
            if (perk == null || !Availability.of(perk).usable() || !hasRoom(capability, perk)) continue;
            capability.resumePerk(perk);
            resumed.add(perk.getKey());
        }
        for (String id : List.copyOf(capability.suspendedPowers)) {
            Power power = RegistryPowers.getPower(id);
            if (power != null && Availability.of(power).usable() && hasPoints(capability, power) && capability.resumePower(power)) {
                resumed.add(power.getKey());
            }
        }
        return new Report(suspended, resumed);
    }

    private static boolean hasRoom(SkillCapability capability, Perk perk) {
        if (PerkGroupManager.firstBlockingGroup(capability, perk.getName()) != null) return false;
        if (RegistryPerks.isBudgetExempt(perk)) return true;
        int cap = RegistryPerks.effectivePerkCap(capability);
        return cap <= 0 || RegistryPerks.countEnabledPerks(capability) < cap;
    }

    private static boolean hasPoints(SkillCapability capability, Power power) {
        return !HandlerCommonConfig.HANDLER.instance().powerEnforcePointBudget
                || PowerEligibility.spentPowerPoints(capability) + power.getTier().pointCost
                <= PowerEligibility.earnedPowerPoints(capability);
    }

    /**
     * Reconciles a player who is online, and tells them once about anything that changed. Attributes
     * are reapplied either way, because a passive may have become available or unavailable.
     */
    public static Report refresh(ServerPlayer player) {
        SkillCapability capability = SkillCapability.get(player);
        if (capability == null) return new Report(List.of(), List.of());
        Report report = reconcile(capability);
        RegistryAttributes.modifierAttributes(player);
        if (report.changed()) {
            announce(player, "message.runicskills.features_suspended", report.suspended());
            announce(player, "message.runicskills.features_resumed", report.resumed());
            RunicQuestBridge.refreshAll(player);
        }
        SyncSkillCapabilityCP.send(player);
        return report;
    }

    private static void announce(ServerPlayer player, String key, List<String> names) {
        if (names.isEmpty()) return;
        player.sendSystemMessage(Component.translatable(key, ComponentUtils.formatList(names, Component::translatable))
                .withStyle(ChatFormatting.GRAY));
    }
}
