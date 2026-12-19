package com.otectus.runicskills.integration;

import com.otectus.runicskills.common.crafting.CraftingExecutionGuard;
import com.otectus.runicskills.common.util.ForgingQualityMath;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.common.util.ForeignComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Overgeared (realistic forging) integration — Tinkering-tree perks. Forge-only by design: Overgeared
 * fires vanilla {@code PlayerEvent.ItemCraftedEvent} when a forged result is taken from its smithing
 * anvils and its three furnaces use vanilla {@code FurnaceResultSlot} (→ {@code ItemSmeltedEvent}).
 * In Overgeared 1.6.20 for NeoForge 1.21.1, forging quality is the {@code overgeared:forging_quality}
 * component (saved as the lower-case quality name) and blueprint progress the
 * {@code overgeared:blueprint_data} component ({@code quality}, {@code tool_type}, {@code uses}).
 * Overgeared derives the quality's durability and mining-speed stats per query (its own
 * {@code ItemStack} mixin), so a post-craft quality upgrade is a legitimate stat change, as it was on
 * 1.20.1. Both are edited through their owner's codec ({@link ForeignComponents}); no
 * {@code net.stirdrem.overgeared} types are referenced, so this class is safe to load with the mod
 * absent.
 *
 * <p>Deliberately NOT implemented (no stable upstream hook): changing minigame tolerance/zones
 * (client-side static state), failure-roll reduction and fuel/input preservation (both internal to the
 * anvil/furnace block entities). Quality upgrades are hard-capped at {@code perfect} — Masterwork
 * remains exclusively Overgeared's own reward path.</p>
 */
public class OvergearedIntegration {

    /**
     * Whether this integration should do anything right now: Overgeared is installed
     * <em>and</em> {@code enableOvergearedIntegration} is on in the configuration in force.
     *
     * <p>The toggle used to be read once, in the mod constructor, to decide whether to register
     * this subscriber at all — so turning it off on a running server left the handlers registered
     * and firing, and turning it on could not register a subscriber that had been skipped
     * (RS10-011). The adapter is now registered whenever its upstream mod is present and every
     * entry point asks this instead, which makes the toggle work live in both directions.
     */
    public static boolean isActive() {
        return isModLoaded() && HandlerCommonConfig.HANDLER.instance().enableOvergearedIntegration;
    }


    private static final String MOD_ID = "overgeared";
    private static final ResourceLocation QUALITY_COMPONENT = ResourceLocation.fromNamespaceAndPath(MOD_ID, "forging_quality");
    /** Blueprint progress (Overgeared {@code BlueprintData}: quality, tool_type, uses). */
    private static final ResourceLocation BLUEPRINT_COMPONENT = ResourceLocation.fromNamespaceAndPath(MOD_ID, "blueprint_data");
    private static final String BLUEPRINT_QUALITY_TAG = "quality";
    private static final String BLUEPRINT_USES_TAG = "uses";
    /** Defensive ceiling for blueprint bonus progress; upstream thresholds are two digits. */
    private static final int MAX_BLUEPRINT_USES = 10_000;

    public static boolean isModLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    @SubscribeEvent
    public void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!isActive()) return;
        // Server authority: the quality tag written below is item NBT the server owns. FakePlayer
        // is a ServerPlayer subclass, so it needs its own clause.
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        if (!isModLoaded()) return;

        ItemStack result = event.getCrafting();
        var registries = player.registryAccess();
        if (!(ForeignComponents.read(result, QUALITY_COMPONENT, registries) instanceof StringTag)) return;
        // Only Overgeared stamps ForgingQuality, and its anvil menus pass their own crafting
        // container to the event — double-check the origin so a coincidental tag from another
        // mod's crafting grid is never touched.
        if (!fromOvergeared(event)) return;
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();

        // STEADY_HAMMER — chance to salvage a poor outcome up to well-forged.
        if (RegistryPerks.STEADY_HAMMER != null && RegistryPerks.STEADY_HAMMER.get().isEnabled(player)
                && player.getRandom().nextDouble() < cfg.steadyHammerPercent / 100.0) {
            String mitigated = ForgingQualityMath.mitigatePoor(quality(result, registries));
            if (mitigated != null) ForeignComponents.write(result, QUALITY_COMPONENT, StringTag.valueOf(mitigated), registries);
        }

        // MASTER_SMITH — late-game chance for one bonus tier, never past perfect.
        if (RegistryPerks.MASTER_SMITH != null && RegistryPerks.MASTER_SMITH.get().isEnabled(player)
                && player.getRandom().nextDouble() < cfg.masterSmithPercent / 100.0) {
            String upgraded = ForgingQualityMath.nextQuality(quality(result, registries));
            if (upgraded != null) ForeignComponents.write(result, QUALITY_COMPONENT, StringTag.valueOf(upgraded), registries);
        }

        // BLUEPRINT_SAVANT — chance for the blueprint used in this forging to gain one bonus point of
        // Uses progress. Only the counter is bumped: level-up itself stays with Overgeared's own
        // increment, whose ">= usesToLevel" check absorbs any overshoot safely.
        if (RegistryPerks.BLUEPRINT_SAVANT != null && RegistryPerks.BLUEPRINT_SAVANT.get().isEnabled(player)
                && player.getRandom().nextDouble() < cfg.blueprintSavantPercent / 100.0) {
            ItemStack blueprint = findOpenBlueprint(player);
            if (!blueprint.isEmpty() && ForeignComponents.read(blueprint, BLUEPRINT_COMPONENT, registries) instanceof CompoundTag bp) {
                int uses = bp.getInt(BLUEPRINT_USES_TAG);
                if (uses >= 0 && uses < MAX_BLUEPRINT_USES) {
                    CompoundTag next = bp.copy();
                    next.putInt(BLUEPRINT_USES_TAG, uses + 1);
                    ForeignComponents.write(blueprint, BLUEPRINT_COMPONENT, next, registries);
                }
            }
        }
    }

    // METALLURGIST — chance for one bonus item when taking Overgeared smelting output (alloy, nether
    // alloy and cast furnaces all use vanilla FurnaceResultSlot, which fires this event). Uses the
    // same bonus-copy idiom as PerkEffectsHandler.onCraft, so quick-move transfers stay dupe-safe.
    @SubscribeEvent
    public void onItemSmelted(PlayerEvent.ItemSmeltedEvent event) {
        if (!isActive()) return;
        // Server authority: this inserts an item. FakePlayer is a ServerPlayer subclass, so an
        // automated furnace is rejected on its own clause.
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        if (!isModLoaded()) return;
        // The bonus must not be observable as another smelt/craft worth rewarding.
        if (CraftingExecutionGuard.isReentrant()) return;

        ItemStack result = event.getSmelting();
        if (result.isEmpty() || !isNamespace(result, MOD_ID)) return;
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        if (RegistryPerks.METALLURGIST != null && RegistryPerks.METALLURGIST.get().isEnabled(player)
                && player.getRandom().nextDouble() < cfg.metallurgistPercent / 100.0) {
            ItemStack bonus = result.copy();
            bonus.setCount(1);
            try (CraftingExecutionGuard.Scope scope = CraftingExecutionGuard.enter()) {
                player.getInventory().placeItemBackInInventory(bonus);
            }
        }
    }

    /** True when the craft event originated from an Overgeared menu/container (class-name check only). */
    private static boolean fromOvergeared(PlayerEvent.ItemCraftedEvent event) {
        if (event.getInventory() != null
                && event.getInventory().getClass().getName().startsWith("net.stirdrem.overgeared")) return true;
        // Fallback: the anvil menu is still open on the crafting player while the result is taken.
        Player player = event.getEntity();
        return player.containerMenu != null
                && player.containerMenu.getClass().getName().startsWith("net.stirdrem.overgeared");
    }

    /**
     * The blueprint sitting in the player's open Overgeared anvil menu, or EMPTY. The craft event's
     * container only exposes the 3x3 grid, so the blueprint slot is reached through the open
     * {@code containerMenu} using vanilla Slot API only.
     */
    private static ItemStack findOpenBlueprint(Player player) {
        if (player.containerMenu == null
                || !player.containerMenu.getClass().getName().startsWith("net.stirdrem.overgeared")) {
            return ItemStack.EMPTY;
        }
        for (Slot slot : player.containerMenu.slots) {
            ItemStack stack = slot.getItem();
            if (stack.isEmpty() || !isNamespace(stack, MOD_ID)) continue;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id != null && id.getPath().contains("blueprint")
                    && ForeignComponents.read(stack, BLUEPRINT_COMPONENT, player.registryAccess()) instanceof CompoundTag tag
                    && tag.contains(BLUEPRINT_QUALITY_TAG, CompoundTag.TAG_STRING)
                    && tag.contains(BLUEPRINT_USES_TAG, CompoundTag.TAG_INT)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** The stack's forging quality name, or null when it has none. */
    private static String quality(ItemStack stack, net.minecraft.core.HolderLookup.Provider registries) {
        return ForeignComponents.read(stack, QUALITY_COMPONENT, registries) instanceof StringTag tag ? tag.getAsString() : null;
    }

    private static boolean isNamespace(ItemStack stack, String namespace) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id != null && namespace.equals(id.getNamespace());
    }
}
