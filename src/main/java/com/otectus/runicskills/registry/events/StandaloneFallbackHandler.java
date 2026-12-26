package com.otectus.runicskills.registry.events;

import com.otectus.runicskills.common.util.DurationMath;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.tide.TideFishingOrigin;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryTags;
import com.otectus.runicskills.registry.availability.Availability;
import com.otectus.runicskills.registry.perks.Perk;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.RegistryObject;

/**
 * The standalone side of the fishing and cooking perks.
 *
 * <p>Each of them belongs to an integration that covers its own mod's catches or dishes. When that
 * integration cannot run, {@link Availability} reports the perk as a fallback and the same reward is
 * given for the vanilla act instead. The two sides ask opposite questions of the same answer, so a
 * catch or a meal can never be rewarded twice. The rewards themselves live here once.
 */
public class StandaloneFallbackHandler {

    private static final String DAY_STAMP_TAG = "runicskills.catch_of_the_day";

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onItemFished(ItemFishedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        if (!(player.level() instanceof ServerLevel level) || event.getDrops().isEmpty()) return;
        // Another mod's hook has its own rules about what a catch is worth.
        if (event.getHookEntity().getType() != EntityType.FISHING_BOBBER || TideFishingOrigin.isTide(event.getHookEntity())) return;

        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        if (standalone(RegistryPerks.ANGLER_LUCK, player)
                && player.getRandom().nextDouble() < cfg.anglerLuckPercent / 100.0) {
            LootTable treasure = level.getServer().getLootData().getLootTable(BuiltInLootTables.FISHING_TREASURE);
            giveFishingLoot(level, player, treasure);
        }
        if (standalone(RegistryPerks.CATCH_OF_THE_DAY, player)) catchOfTheDay(level, player);
        if (standalone(RegistryPerks.ANGLERS_INSIGHT, player)) anglersInsight(player);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onMealFinished(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide() || player.isCreative()) return;
        FoodProperties food = event.getItem().getFoodProperties(player);
        if (food == null || !event.getItem().is(RegistryTags.Items.STANDALONE_MEALS)) return;
        if (standalone(RegistryPerks.NOURISHING_MEAL, player)) nourish(player, food);
        if (standalone(RegistryPerks.COMFORT_FOOD, player)) comfort(player);
    }

    private static boolean standalone(RegistryObject<Perk> perk, Player player) {
        return Availability.isFallback(perk) && perk.get().isEnabled(player);
    }

    // -- The rewards, shared with the integrations ----------------------------------------------------

    /** The first catch of each Minecraft day grants a short Luck effect. */
    public static void catchOfTheDay(ServerLevel level, ServerPlayer player) {
        long day = level.getDayTime() / 24000L;
        if (player.getPersistentData().getLong(DAY_STAMP_TAG) == day + 1) return; // +1 so day 0 != missing tag
        player.getPersistentData().putLong(DAY_STAMP_TAG, day + 1);
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        int ticks = DurationMath.secondsToTicks(Math.max(1, cfg.catchOfTheDayDuration));
        player.addEffect(new MobEffectInstance(MobEffects.LUCK, ticks, 0));
    }

    /** Flat bonus experience per catch, which feeds skill levelling without touching drops. */
    public static void anglersInsight(ServerPlayer player) {
        int boost = HandlerCommonConfig.HANDLER.instance().anglersInsightBoost;
        if (boost > 0) player.giveExperiencePoints(boost);
    }

    /** One extra roll of a fishing table, handed to the player. */
    public static void giveFishingLoot(ServerLevel level, ServerPlayer player, LootTable table) {
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.TOOL, player.getMainHandItem())
                .withOptionalParameter(LootContextParams.THIS_ENTITY, player)
                .create(LootContextParamSets.FISHING);
        for (ItemStack stack : table.getRandomItems(params)) {
            if (!stack.isEmpty()) player.getInventory().placeItemBackInInventory(stack);
        }
    }

    /**
     * A share of the meal's saturation again. Saturation is capped at the current food level, as in
     * vanilla, so this can never grant an unlimited buffer.
     */
    public static void nourish(Player player, FoodProperties food) {
        float saturation = food.getNutrition() * food.getSaturationModifier() * 2.0f;
        float bonus = saturation * HandlerCommonConfig.HANDLER.instance().nourishingMealPercent / 100.0f;
        if (bonus <= 0) return;
        FoodData data = player.getFoodData();
        data.setSaturation(Math.min(data.getSaturationLevel() + bonus, data.getFoodLevel()));
    }

    /** A chance for a warm meal to clear one harmful effect. */
    public static void comfort(Player player) {
        if (player.getRandom().nextDouble() >= HandlerCommonConfig.HANDLER.instance().comfortFoodPercent / 100.0) return;
        player.getActiveEffects().stream()
                .filter(e -> e.getEffect().getCategory() == MobEffectCategory.HARMFUL)
                .findFirst()
                .ifPresent(e -> player.removeEffect(e.getEffect()));
    }
}
