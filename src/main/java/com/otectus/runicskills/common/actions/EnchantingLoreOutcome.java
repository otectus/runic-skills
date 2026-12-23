package com.otectus.runicskills.common.actions;

import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * What the four Enchanting Lore perks do once an enchant has actually happened, stated once.
 *
 * <p>These bodies lived inside {@code MixEnchantmentMenu.clickMenuButton}'s return hook, which is the
 * right place for a vanilla table and the wrong place for any system that reimplements the button:
 * Immersive Enchanting's ritual adapter mirrors {@code clickMenuButton} step for step and never calls
 * it, so Lapis Conservation, Elder Knowledge, Enchantment Insight and Tome of Knowledge silently did
 * nothing while a ritual was played. The mixin and the ritual bridge now call the same methods with
 * what each of them knows: how much lapis and how many levels were charged, and the live result.
 */
public final class EnchantingLoreOutcome {
    private EnchantingLoreOutcome() {
    }

    /** Lapis Conservation: each lapis spent rolls its own refund, so the perk reads as a per-lapis chance. */
    public static int lapisConservation(Player player, int lapisSpent) {
        if (player == null || lapisSpent <= 0 || player.getAbilities().instabuild) return 0;
        if (RegistryPerks.LAPIS_CONSERVATION == null || !RegistryPerks.LAPIS_CONSERVATION.get().isEnabled(player)) return 0;
        double chance = HandlerCommonConfig.HANDLER.instance().lapisConservationPercent / 100.0;
        int refunded = 0;
        for (int i = 0; i < lapisSpent; i++) {
            if (player.getRandom().nextDouble() < chance) refunded++;
        }
        if (refunded > 0) {
            ItemStack lapis = new ItemStack(Items.LAPIS_LAZULI, refunded);
            if (!player.getInventory().add(lapis)) player.drop(lapis, false);
        }
        return refunded;
    }

    /** Elder Knowledge: a share of the levels actually charged comes back, never more than were charged. */
    public static int elderKnowledge(Player player, int levelsCharged) {
        if (player == null || levelsCharged <= 0) return 0;
        if (RegistryPerks.ELDER_KNOWLEDGE == null || !RegistryPerks.ELDER_KNOWLEDGE.get().isEnabled(player)) return 0;
        double share = Math.min(1.0, HandlerCommonConfig.HANDLER.instance().elderKnowledgePercent / 100.0);
        int levels = (int) Math.floor(levelsCharged * share);
        if (levels > 0) player.giveExperienceLevels(levels);
        return levels;
    }

    /** Elder Knowledge for Apothic Enchanting: refunds a share of the exact XP points charged. */
    public static int elderKnowledgePoints(Player player, int xpPointsCharged) {
        if (player == null || xpPointsCharged <= 0 || player.getAbilities().instabuild) return 0;
        if (RegistryPerks.ELDER_KNOWLEDGE == null || !RegistryPerks.ELDER_KNOWLEDGE.get().isEnabled(player)) return 0;
        int refunded = computeRefundedXpPoints(xpPointsCharged, HandlerCommonConfig.HANDLER.instance().elderKnowledgePercent);
        if (refunded > 0) player.giveExperiencePoints(refunded);
        return refunded;
    }

    public static int computeRefundedXpPoints(int xpPointsCharged, int elderKnowledgePercent) {
        if (xpPointsCharged <= 0 || elderKnowledgePercent <= 0) return 0;
        double share = Math.min(1.0, elderKnowledgePercent / 100.0);
        return Math.min(xpPointsCharged, (int) Math.floor(xpPointsCharged * share));
    }

    /**
     * Enchantment Insight and Tome of Knowledge on the item the table produced. {@code isEnchanted()}
     * is the proof the enchant happened; an empty or bare result means there is nothing to improve.
     */
    public static void improveResult(Player player, ItemStack result) {
        if (player == null || result == null || result.isEmpty() || !result.isEnchanted()) return;
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        addExtraEnchantments(player, result, config);
        deepenBookEnchantment(player, result, config);
    }

    /**
     * Enchantment Insight — "Enchanting table shows extra enchantment options".
     *
     * <p>The table has exactly three offers, laid out in the screen's own texture, and no mod can add a
     * fourth without replacing the GUI. What a player wants from more options is a better result, so
     * the perk delivers the result instead: the enchant they chose comes out carrying additional
     * enchantments it could legitimately have had — only ones the item accepts and that do not conflict
     * with what it already carries, the same rule the anvil's Enchantment Stacking follows.
     */
    private static void addExtraEnchantments(Player player, ItemStack result, HandlerCommonConfig config) {
        if (RegistryPerks.ENCHANTMENT_INSIGHT == null || !RegistryPerks.ENCHANTMENT_INSIGHT.get().isEnabled(player)) return;
        int extra = (int) config.enchantmentInsightAmplifier;
        if (extra <= 0) return;

        boolean book = result.is(Items.ENCHANTED_BOOK);
        for (int added = 0; added < extra; added++) {
            Map<net.minecraft.core.Holder<Enchantment>, Integer> present = com.otectus.runicskills.common.util.Enchants.on(result);
            List<net.minecraft.core.Holder<Enchantment>> candidates = new ArrayList<>();
            for (net.minecraft.core.Holder<Enchantment> candidate
                    : com.otectus.runicskills.common.util.Enchants.all(player.level().registryAccess())) {
                if (present.containsKey(candidate)) continue;
                if (com.otectus.runicskills.common.util.Enchants.isCurse(candidate)
                        || com.otectus.runicskills.common.util.Enchants.isTreasure(candidate)) continue;
                if (!book && !result.supportsEnchantment(candidate)) continue;
                if (present.keySet().stream().anyMatch(p -> !Enchantment.areCompatible(p, candidate))) continue;
                candidates.add(candidate);
            }
            if (candidates.isEmpty()) return;
            net.minecraft.core.Holder<Enchantment> chosen = candidates.get(player.getRandom().nextInt(candidates.size()));
            // Books carry stored enchantments and anything else carries enchantments; Enchants.set
            // writes whichever this stack has, as EnchantedBookItem.addEnchantment and enchant did.
            present.put(chosen, 1);
            com.otectus.runicskills.common.util.Enchants.set(result, present);
        }
    }

    /**
     * Tome of Knowledge — "Books store more enchantment levels". Books, and only books: one enchantment
     * on it goes up by one, never past the enchantment's own maximum.
     */
    private static void deepenBookEnchantment(Player player, ItemStack result, HandlerCommonConfig config) {
        if (RegistryPerks.TOME_OF_KNOWLEDGE == null || !RegistryPerks.TOME_OF_KNOWLEDGE.get().isEnabled(player)) return;
        if (!result.is(Items.ENCHANTED_BOOK)) return;
        double chance = config.tomeOfKnowledgePercent / 100.0;
        if (chance <= 0 || player.getRandom().nextDouble() >= chance) return;

        Map<net.minecraft.core.Holder<Enchantment>, Integer> present = com.otectus.runicskills.common.util.Enchants.on(result);
        for (Map.Entry<net.minecraft.core.Holder<Enchantment>, Integer> entry : present.entrySet()) {
            if (entry.getValue() >= entry.getKey().value().getMaxLevel()) continue;
            entry.setValue(entry.getValue() + 1);
            com.otectus.runicskills.common.util.Enchants.set(result, present);
            return;
        }
    }
}
