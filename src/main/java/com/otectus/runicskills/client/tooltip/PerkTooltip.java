package com.otectus.runicskills.client.tooltip;

import com.otectus.runicskills.client.core.Utils;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerConfigClient;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.availability.Availability;
import com.otectus.runicskills.registry.availability.FeatureAvailability;
import com.otectus.runicskills.registry.perks.Perk;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class PerkTooltip {

    private PerkTooltip() {}

    public static List<Component> tooltip(Perk perk) {
        List<Component> list = new ArrayList<>();
        SkillCapability localCap = SkillCapability.getLocal();

        // Three states, not two. canPerk() is false both for a perk the player cannot have yet and
        // for one they have unlocked but never switched on, and rendering a single red "Perk
        // Disabled" for both told a player at Tinkering 10 that a level-2 perk was unavailable —
        // the state that actually applied was "unspent", and nothing on the tooltip said so.
        // A perk that cannot work on this server at all says so, and why, instead.
        FeatureAvailability availability = Availability.of(perk);
        boolean unavailable = !availability.usable();
        boolean perkActive = !unavailable && perk.canPerk();
        boolean levelMet = !unavailable && perk.getToggle();
        int playerLevel = localCap != null ? localCap.getSkillLevel(perk.getSkill()) : 0;

        boolean packMuleDeferred = RegistryPerks.PACK_MULE.isPresent()
                && perk == RegistryPerks.PACK_MULE.get()
                && com.otectus.runicskills.common.inventory.PlayerStackPolicy.isDeferred();
        int learnedRank = localCap != null ? localCap.getPerkRank(perk) : 0;
        int currentRank = perkActive ? perk.getPlayerRank() : (packMuleDeferred ? learnedRank : 0);

        // Rank 0 used to render as "I" here (Math.max(1, currentRank)) while the rank line below
        // rendered "-", so one tooltip gave two answers for the same perk. An unspent perk now
        // carries no numeral at all.
        list.add(Component.translatable("tooltip.perk.title").append(Component.translatable(perk.getKey()))
                .append(perk.getMaxRank() > 1 && currentRank > 0
                        ? Component.literal(" " + Utils.intToRoman(currentRank)).withStyle(ChatFormatting.LIGHT_PURPLE)
                        : Component.empty())
                .withStyle(ChatFormatting.AQUA));

        String statusKey;
        ChatFormatting statusColour;
        if (perkActive) {
            statusKey = "tooltip.perk.description.on";
            statusColour = ChatFormatting.GREEN;
        } else if (unavailable) {
            statusKey = availability.reason() == FeatureAvailability.Reason.DISABLED_BY_CONFIG
                    ? "tooltip.perk.description.off" : "tooltip.runicskills.feature.unavailable";
            statusColour = ChatFormatting.RED;
        } else if (levelMet) {
            // The case the player is overwhelmingly likely to be looking at: earned, not yet spent.
            statusKey = "tooltip.perk.description.unspent";
            statusColour = ChatFormatting.YELLOW;
        } else {
            statusKey = "tooltip.perk.description.locked";
            statusColour = ChatFormatting.RED;
        }
        list.add(Component.translatable(statusKey).withStyle(statusColour));

        if (unavailable && !packMuleDeferred && availability.reason() != FeatureAvailability.Reason.DISABLED_BY_CONFIG) {
            list.add(availability.describe().withStyle(ChatFormatting.YELLOW));
        }
        if (learnedRank > 0 && !packMuleDeferred && (unavailable || localCap.isPerkSuspended(perk))) {
            list.add(Component.translatable(unavailable ? "tooltip.runicskills.feature.kept"
                    : "tooltip.runicskills.feature.resume").withStyle(ChatFormatting.GRAY));
        }
        if (availability.isFallback()) {
            list.add(Component.translatable("tooltip.runicskills.feature.fallback", availability.describe())
                    .withStyle(ChatFormatting.DARK_AQUA));
        }

        var clientPlayer = net.minecraft.client.Minecraft.getInstance().player;
        if (!unavailable && clientPlayer != null
                && !com.otectus.runicskills.registry.ContentGateHooks.perkAvailable(clientPlayer, perk)) {
            list.add(Component.translatable("tooltip.perk.class_restricted")
                    .withStyle(ChatFormatting.RED));
        }

        // ParCool tree prerequisite. Names the nearest missing ancestor, which is the perk the player
        // has to switch on next. The Shift view states the prerequisite in its requirement section,
        // so it is not repeated here.
        Perk missingPrerequisite =
                com.otectus.runicskills.integration.ParCoolActionCatalog.missingPrerequisiteInCapability(localCap, perk);
        if (!unavailable && missingPrerequisite != null && !Screen.hasShiftDown()) {
            list.add(Component.translatable("tooltip.perk.parcool.prerequisite_required",
                    Component.translatable(missingPrerequisite.getKey())).withStyle(ChatFormatting.RED));
        }

        if (!unavailable && !perkActive && localCap != null) {
            com.otectus.runicskills.registry.perks.PerkGroup blockingGroup =
                    com.otectus.runicskills.registry.perks.PerkGroupManager.firstBlockingGroup(localCap, perk.getName());
            if (blockingGroup != null) {
                String msgKey = blockingGroup.messageKey();
                if (msgKey != null && !msgKey.isBlank()) {
                    list.add(Component.translatable(msgKey).withStyle(ChatFormatting.RED));
                } else {
                    list.add(Component.translatable("tooltip.perk.group_blocked", blockingGroup.maxActive())
                            .withStyle(ChatFormatting.RED));
                }
            }
            int configuredSwapTicks = com.otectus.runicskills.common.util.PerkSwapCooldownMath.clampConfiguredTicks(
                    com.otectus.runicskills.handler.HandlerCommonConfig.HANDLER.instance().perkSwapCooldownTicks);
            int effectiveSwapTicks = com.otectus.runicskills.common.util.PerkSwapCooldownMath.effectiveRemainingTicks(
                    localCap.getCooldown(SkillCapability.COOLDOWN_PERK_SWAP), configuredSwapTicks);
            if (effectiveSwapTicks > 0) {
                list.add(Component.translatable("tooltip.perk.swap_cooldown",
                        com.otectus.runicskills.common.util.PerkSwapCooldownMath.remainingSecondsCeil(effectiveSwapTicks))
                        .withStyle(ChatFormatting.GOLD));
            } else if (configuredSwapTicks > 0 && Screen.hasShiftDown()) {
                list.add(Component.translatable("tooltip.perk.swap_cooldown_configured",
                        com.otectus.runicskills.common.util.PerkSwapCooldownMath.remainingSecondsCeil(configuredSwapTicks))
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }

        // Active-perk cap feedback. Only shown when a cap is actually in effect (flat maxActivePerks
        // and/or the scaled perksPerGlobalLevel, scaled by EARNED global level). effectivePerkCap
        // returns 0 when unlimited. Skipped for a ParCool action perk while those are exempt from
        // the budget: the server lets it activate at or over the cap, so a red count would lie.
        if (localCap != null && !unavailable && !RegistryPerks.isBudgetExempt(perk)) {
            int effectiveCap = RegistryPerks.effectivePerkCap(localCap);
            if (effectiveCap > 0) {
                int active = RegistryPerks.countEnabledPerks(localCap);
                list.add(Component.translatable("tooltip.perk.active_cap", active, effectiveCap)
                        .withStyle(active >= effectiveCap ? ChatFormatting.RED : ChatFormatting.DARK_GRAY));
                if (active > effectiveCap) {
                    // Over budget (e.g. config lowered): perk activation is frozen until respec.
                    list.add(Component.translatable("tooltip.perk.over_budget").withStyle(ChatFormatting.RED));
                } else {
                    // When the EARNED-global-level scaled cap is the binding, still-growing constraint,
                    // show the earned global level that unlocks the next perk slot.
                    com.otectus.runicskills.handler.HandlerCommonConfig cfg =
                            com.otectus.runicskills.handler.HandlerCommonConfig.HANDLER.instance();
                    float ratio = cfg.perksPerGlobalLevel;
                    boolean flatBinds = cfg.maxActivePerks > 0 && effectiveCap >= cfg.maxActivePerks;
                    boolean ceilingBinds = cfg.maxPerkBudgetCap > 0 && effectiveCap >= cfg.maxPerkBudgetCap;
                    if (ratio > 0f && !flatBinds && !ceilingBinds) {
                        int nextThreshold = (int) Math.ceil((effectiveCap + 1) / (double) ratio);
                        list.add(Component.translatable("tooltip.perk.next_slot", nextThreshold)
                                .withStyle(ChatFormatting.DARK_GRAY));
                    }
                }
            }
        }
        if (RegistryPerks.PACK_MULE.isPresent() && perk == RegistryPerks.PACK_MULE.get()) {
            if (packMuleDeferred) {
                list.add(Component.translatable("tooltip.perk.pack_mule.deferred",
                        com.otectus.runicskills.common.inventory.PlayerStackPolicy.deferralProviderLabel())
                        .withStyle(ChatFormatting.YELLOW));
                if (learnedRank > 0) {
                    list.add(Component.translatable("tooltip.perk.pack_mule.retained_rank",
                            Utils.intToRoman(Math.min(3, learnedRank))).withStyle(ChatFormatting.GRAY));
                }
            } else if (!unavailable) {
                var player = net.minecraft.client.Minecraft.getInstance().player;
                int activeRank = com.otectus.runicskills.common.inventory.PlayerStackPolicy.rank(player);
                list.add(Component.translatable("tooltip.perk.pack_mule.capacity", 64 * (activeRank + 1),
                        64 * (Math.min(3, activeRank + 1) + 1)).withStyle(ChatFormatting.GOLD));
            }
        }
        list.add(Component.empty());
        if (Screen.hasShiftDown()) {
            list.add(Component.empty()
                    .append(Component.translatable(perk.getKey()).withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.UNDERLINE))
                    .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                    .append(perk.getMutableDescription(perk.getDescription()).withStyle(ChatFormatting.GRAY)));
            list.add(Component.empty());
            list.add(Component.translatable("tooltip.perk.description.level_requirement").withStyle(ChatFormatting.DARK_PURPLE));
            if (perk.requiredLevel > 0) {
                list.add(Component.literal(" ").append(Component.translatable("tooltip.perk.description.available", Component.literal(String.valueOf(perk.getLvl())).withStyle(ChatFormatting.GREEN))).withStyle(ChatFormatting.DARK_AQUA));
                // Whether the requirement is satisfied was never stated, so "Available at level 2"
                // read as a pending gate to a player who had passed it eight levels ago.
                list.add(Component.literal(" ").append(Component.translatable(
                        levelMet ? "tooltip.perk.description.requirement_met"
                                 : "tooltip.perk.description.requirement_unmet",
                        String.valueOf(playerLevel)))
                        .withStyle(levelMet ? ChatFormatting.GREEN : ChatFormatting.RED));
                String parentPerkId = com.otectus.runicskills.integration.ParCoolActionCatalog.parentPerkId(perk.getName());
                if (parentPerkId != null && com.otectus.runicskills.integration.ParCoolActionCatalog.prerequisitesEnforced()) {
                    Perk shown = missingPrerequisite != null ? missingPrerequisite : RegistryPerks.getPerk(parentPerkId);
                    if (shown != null && (missingPrerequisite != null || !RegistryPerks.isDisabled(shown))) {
                        boolean prereqMet = missingPrerequisite == null;
                        list.add(Component.literal(" ").append(Component.translatable(
                                prereqMet ? "tooltip.perk.parcool.prerequisite_met" : "tooltip.perk.parcool.prerequisite_required",
                                Component.translatable(shown.getKey())))
                                .withStyle(prereqMet ? ChatFormatting.GREEN : ChatFormatting.RED));
                    }
                }
            } else {
                list.add(Component.translatable("tooltip.perk.description.off").withStyle(ChatFormatting.RED));
            }

            if (perk.getMaxRank() > 1) {
                list.add(Component.empty());
                String currentRoman = currentRank > 0 ? Utils.intToRoman(currentRank) : "-";
                String maxRoman = Utils.intToRoman(perk.getMaxRank());
                list.add(Component.translatable("tooltip.perk.rank", currentRoman, maxRoman).withStyle(ChatFormatting.LIGHT_PURPLE));
                if (!unavailable && currentRank < perk.getMaxRank()) {
                    int nextLevel = perk.getLevelForRank(currentRank + 1);
                    list.add(Component.translatable("tooltip.perk.next_rank", nextLevel).withStyle(ChatFormatting.GRAY));
                }
            }
        } else {
            list.add(Component.translatable("tooltip.general.description.more_information").withStyle(ChatFormatting.YELLOW));
        }
        if (HandlerConfigClient.showPerkModName.get()) {
            list.add(Component.literal(Utils.getModName(perk.getMod())).withStyle(ChatFormatting.BLUE).withStyle(ChatFormatting.ITALIC));
        }
        // Clamp wide translation strings so the tooltip doesn't overflow at GUI scale 4 / 4K.
        return TooltipWrap.wrap(list, 200);
    }
}
