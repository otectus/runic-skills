package com.otectus.runicskills.registry.perks;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.util.ProcRoll;
import com.otectus.runicskills.config.ConfigParser;
import com.otectus.runicskills.handler.HandlerConvergenceItemsConfig;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ConvergencePerk {
    public static ArrayList<ItemDrops> items = null;

    public static ItemStack drop(ItemStack getCrafting) {
        ItemStack stack = null;

        ArrayList<ItemDrops> itemDrops = getItems();

        if (itemDrops == null || itemDrops.isEmpty()){
           return stack;
        }

        for (ItemDrops drops : itemDrops) {
            if (drops.getCraftingItem != null && drops.getConvergenceItem != null &&
                    getCrafting.is(drops.getCraftingItem)) {
                stack = drops.getConvergenceItem.getDefaultInstance();
            }
        }

        return stack;
    }

    /** Rolls the Convergence perk for a manufactured output and drops the recovered material if eligible. */
    public static boolean tryAward(ServerPlayer player, ItemStack crafted) {
        if (player == null || crafted == null || crafted.isEmpty()) return false;
        if (RegistryPerks.CONVERGENCE == null || !RegistryPerks.CONVERGENCE.get().isEnabled(player)) {
            return false;
        }
        double[] values = RegistryPerks.CONVERGENCE.get().getActiveValue(player);
        double chance = values.length > 0 ? values[0] : 0.0;
        if (chance >= 100 || ProcRoll.rolls(chance)) {
            ItemStack convergenceItem = drop(crafted);
            if (convergenceItem != null && !convergenceItem.isEmpty()) {
                player.drop(convergenceItem, false);
                return true;
            }
        }
        return false;
    }

    public static ArrayList<ItemDrops> getItems() {
        if (items != null){
            return items;
        }

        // If the user didn't set up any items or somehow doesn't have the file correctly set up, this will be null or empty.
        if (HandlerConvergenceItemsConfig.HANDLER.instance().convergenceItemList == null ||
                HandlerConvergenceItemsConfig.HANDLER.instance().convergenceItemList.isEmpty()) {
           return new ArrayList<ItemDrops>();
        }

        List<String> configList = HandlerConvergenceItemsConfig.HANDLER.instance().convergenceItemList;
        items = new ArrayList<>();

        for (String getValue : configList) {
            try {
                var parts = ConfigParser.splitExact(getValue, "#", 2, "Convergence");
                if (parts.isEmpty()) continue;

                var craftingItem = ConfigParser.parseItem(parts.get()[0], "Convergence");
                var convergenceItem = ConfigParser.parseItem(parts.get()[1], "Convergence");

                if (craftingItem.isPresent() && convergenceItem.isPresent()) {
                    items.add(new ItemDrops(craftingItem.get(), convergenceItem.get()));
                }
            } catch (Exception e) {
                RunicSkills.getLOGGER().warn(">> Skipping invalid convergence entry '{}': {}", getValue, e.getMessage());
            }
        }
        return items;
    }

    public static final class ItemDrops {
        private final Item getCraftingItem;
        private final Item getConvergenceItem;

        public ItemDrops(Item getCraftingItem, Item getConvergenceItem) {
            this.getCraftingItem = getCraftingItem;
            this.getConvergenceItem = getConvergenceItem;
        }

    }

    public static List<String> defaultItemList = Arrays.asList("minecraft:iron_sword#minecraft:iron_ingot", "minecraft:iron_pickaxe#minecraft:iron_ingot", "minecraft:iron_axe#minecraft:iron_ingot", "minecraft:iron_shovel#minecraft:iron_nugget", "minecraft:iron_hoe#minecraft:iron_ingot", "minecraft:golden_sword#minecraft:gold_ingot", "minecraft:golden_pickaxe#minecraft:gold_ingot", "minecraft:golden_axe#minecraft:gold_ingot", "minecraft:golden_shovel#minecraft:gold_ingot", "minecraft:golden_hoe#minecraft:gold_ingot", "minecraft:diamond_sword#minecraft:diamond", "minecraft:diamond_pickaxe#minecraft:diamond", "minecraft:diamond_axe#minecraft:diamond", "minecraft:chainmail_helmet#minecraft:iron_nugget", "minecraft:chainmail_chestplate#minecraft:iron_nugget", "minecraft:chainmail_leggings#minecraft:iron_nugget", "minecraft:chainmail_boots#minecraft:iron_nugget", "minecraft:iron_helmet#minecraft:iron_ingot", "minecraft:iron_chestplate#minecraft:iron_ingot", "minecraft:iron_leggings#minecraft:iron_ingot", "minecraft:iron_boots#minecraft:iron_ingot", "minecraft:golden_helmet#minecraft:gold_ingot", "minecraft:golden_chestplate#minecraft:gold_ingot", "minecraft:golden_leggings#minecraft:gold_ingot", "minecraft:golden_boots#minecraft:gold_ingot", "minecraft:diamond_helmet#minecraft:diamond", "minecraft:diamond_chestplate#minecraft:diamond", "minecraft:diamond_leggings#minecraft:diamond", "minecraft:diamond_boots#minecraft:diamond", "minecraft:netherite_upgrade_smithing_template#minecraft:diamond", "minecraft:sentry_armor_trim_smithing_template#minecraft:diamond", "minecraft:vex_armor_trim_smithing_template#minecraft:diamond", "minecraft:wild_armor_trim_smithing_template#minecraft:diamond", "minecraft:coast_armor_trim_smithing_template#minecraft:diamond", "minecraft:dune_armor_trim_smithing_template#minecraft:diamond", "minecraft:wayfinder_armor_trim_smithing_template#minecraft:diamond", "minecraft:raiser_armor_trim_smithing_template#minecraft:diamond", "minecraft:shaper_armor_trim_smithing_template#minecraft:diamond", "minecraft:host_armor_trim_smithing_template#minecraft:diamond", "minecraft:ward_armor_trim_smithing_template#minecraft:diamond", "minecraft:silence_armor_trim_smithing_template#minecraft:diamond", "minecraft:tide_armor_trim_smithing_template#minecraft:diamond", "minecraft:snout_armor_trim_smithing_template#minecraft:diamond", "minecraft:rib_armor_trim_smithing_template#minecraft:diamond", "minecraft:eye_armor_trim_smithing_template#minecraft:diamond", "minecraft:spire_armor_trim_smithing_template#minecraft:diamond");
}


