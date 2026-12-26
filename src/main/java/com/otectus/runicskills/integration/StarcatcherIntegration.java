package com.otectus.runicskills.integration;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.events.StandaloneFallbackHandler;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Starcatcher (fishing minigame) integration — Fortune/Dexterity-tree perks. Forge-only by design:
 * Starcatcher posts vanilla {@code ItemFishedEvent} for every successful catch (with a fake vanilla
 * FishingHook). Version 2.3 uses a treasure loot table; version 3.1.4.1 uses its native per-fish
 * treasure API through {@link StarcatcherNativeTreasure}. A catch is recognized as
 * Starcatcher's by a {@code starcatcher}-namespaced drop;
 * catches routed through Starcatcher's vanilla-loot modifier are indistinguishable from rod fishing
 * and are deliberately not boosted.
 *
 * <p>Deliberately NOT implemented (no stable upstream hook): minigame difficulty/success-window
 * changes (data-driven {@code FishProperties.Difficulty} consumed internally) and bait/tackle
 * preservation (consumption is an internal rod data write with no event). The event's drops list is a
 * copy, so rewards are never mutated or duplicated — angler_luck only ever performs one additive
 * bonus roll using Starcatcher's own treasure rules.</p>
 */
public class StarcatcherIntegration {

    /**
     * Whether this integration should do anything right now: Starcatcher is installed
     * <em>and</em> {@code enableStarcatcherIntegration} is on in the configuration in force.
     *
     * <p>The toggle used to be read once, in the mod constructor, to decide whether to register
     * this subscriber at all — so turning it off on a running server left the handlers registered
     * and firing, and turning it on could not register a subscriber that had been skipped
     * (RS10-011). The adapter is now registered whenever its upstream mod is present and every
     * entry point asks this instead, which makes the toggle work live in both directions.
     */
    public static boolean isActive() {
        return isModLoaded() && HandlerCommonConfig.HANDLER.instance().enableStarcatcherIntegration;
    }


    private static final String MOD_ID = "starcatcher";
    private static final ResourceLocation TREASURE_TABLE =
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "gameplay/fishing/treasure");

    public static boolean isModLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public void onItemFished(ItemFishedEvent event) {
        // Tide posts copied drops before delivery/bait/journal commit, including foreign fish.
        // This ownership exclusion applies even when Tide's new benefits are disabled.
        if (com.otectus.runicskills.integration.tide.TideFishingOrigin.isTide(event.getHookEntity())) return;
        if (!isActive()) return;
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        if (!isModLoaded() || !(player.level() instanceof ServerLevel level)) return;
        if (!hasStarcatcherDrop(event)) return;
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();

        // ANGLER_LUCK — one additive bonus roll of Starcatcher's treasure table. Conditional on a
        // legitimate catch, so Starcatcher's own biome/weather/daytime restrictions already applied.
        if (RegistryPerks.ANGLER_LUCK.get().isEnabled(player)
                && player.getRandom().nextDouble() < cfg.anglerLuckPercent / 100.0) {
            rollBonusTreasure(level, player);
        }

        if (RegistryPerks.CATCH_OF_THE_DAY.get().isEnabled(player)) StandaloneFallbackHandler.catchOfTheDay(level, player);
        if (RegistryPerks.ANGLERS_INSIGHT.get().isEnabled(player)) StandaloneFallbackHandler.anglersInsight(player);
    }

    private static boolean hasStarcatcherDrop(ItemFishedEvent event) {
        for (ItemStack drop : event.getDrops()) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(drop.getItem());
            if (id != null && MOD_ID.equals(id.getNamespace())) return true;
        }
        return false;
    }

    private static void rollBonusTreasure(ServerLevel level, ServerPlayer player) {
        try {
            // Starcatcher 3 moved treasure into a per-fish data map. Its former loot-table
            // identifier no longer exists; use the native API and the actual in-flight catch.
            if (StarcatcherNativeTreasure.isCurrentProfile()) {
                ItemStack bonus = StarcatcherNativeTreasure.roll(player);
                if (!bonus.isEmpty()) player.getInventory().placeItemBackInInventory(bonus);
                return;
            }
            LootTable table = level.getServer().reloadableRegistries().getLootTable(
                    net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, TREASURE_TABLE));
            if (table == LootTable.EMPTY) {
                // Starcatcher renamed or removed the table. Angler's Luck then grants nothing,
                // which is the right behaviour but was previously indistinguishable from bad luck
                // because nothing was logged at any level.
                RunicSkills.getLOGGER().debug("Angler's Luck: treasure table {} is missing; bonus roll skipped.", TREASURE_TABLE);
                return;
            }
            StandaloneFallbackHandler.giveFishingLoot(level, player, table);
        } catch (Exception e) {
            // A datapack-broken treasure table must never take the catch down with it.
            RunicSkills.getLOGGER().debug("Angler's Luck bonus treasure roll failed: {}", e.toString());
        }
    }
}
