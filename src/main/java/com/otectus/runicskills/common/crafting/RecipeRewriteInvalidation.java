package com.otectus.runicskills.common.crafting;

import com.otectus.runicskills.RunicSkills;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

import net.neoforged.fml.common.EventBusSubscriber;
/**
 * Drops the recipe-derived indices again after mods that rewrite the recipe manager have done so.
 *
 * <p>{@link CraftingConversionIndex} and {@link MasterResearcherRecipeIndex} rebuild lazily after a
 * reload listener invalidates them. Immersive Smithing and Immersive Tanning replace the recipe
 * manager's contents on {@code ServerStartedEvent} and on {@code OnDatapackSyncEvent} — after every
 * reload listener has run — so an index built between the two would describe recipes that no longer
 * exist (the removed metal and leather equipment recipes) and miss the automatic ones. Invalidating
 * at the lowest priority on the same two events costs one lazy rebuild and closes the window.
 */
@EventBusSubscriber(modid = RunicSkills.MOD_ID)
public final class RecipeRewriteInvalidation {
    private RecipeRewriteInvalidation() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onServerStarted(ServerStartedEvent event) {
        invalidate();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) invalidate();
    }

    private static void invalidate() {
        CraftingConversionIndex.invalidate();
        MasterResearcherRecipeIndex.invalidate();
    }
}
