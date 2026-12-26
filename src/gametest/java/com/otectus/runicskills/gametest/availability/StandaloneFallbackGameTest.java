package com.otectus.runicskills.gametest.availability;

import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.combat.RunicHurtEvent;
import com.otectus.runicskills.gametest.MockPlayers;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.availability.Availability;
import com.otectus.runicskills.registry.perks.Perk;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.List;

import static com.otectus.runicskills.gametest.availability.AvailabilityFixtures.check;
import static com.otectus.runicskills.gametest.availability.AvailabilityFixtures.mastered;

/**
 * What each fallback perk does in vanilla terms, through the real events. In a profile where the
 * perk is native the same act must give nothing, so the two behaviours cannot stack.
 */
@GameTestHolder("runicskills")
@PrefixGameTestTemplate(false)
public class StandaloneFallbackGameTest {

    private static final String EMPTY = "empty";

    @GameTest(template = EMPTY)
    public static void vanillaCatchesCarryTheFishingPerks(GameTestHelper helper) {
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        int chance = config.anglerLuckPercent;
        ServerPlayer player = player(helper, "fallback_fishing", RegistryPerks.CATCH_OF_THE_DAY,
                RegistryPerks.ANGLERS_INSIGHT, RegistryPerks.ANGLER_LUCK);
        boolean standalone = Availability.isFallback(RegistryPerks.ANGLER_LUCK);
        try {
            config.anglerLuckPercent = 100;
            fish(helper, player);
            check(player.hasEffect(MobEffects.LUCK) == standalone, "Catch of the Day on a vanilla catch: " + !standalone);
            check(player.totalExperience == (standalone ? config.anglersInsightBoost : 0), "Angler's Insight gave " + player.totalExperience);
            check(player.getInventory().isEmpty() != standalone, "Angler's Luck rolled the treasure table: " + !standalone);
            player.removeAllEffects();
            fish(helper, player);
            check(!player.hasEffect(MobEffects.LUCK), "the second catch of a day granted Luck again");
        } finally {
            config.anglerLuckPercent = chance;
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void vanillaMealsCarryTheCookingPerks(GameTestHelper helper) {
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        int comfort = config.comfortFoodPercent;
        ServerPlayer player = player(helper, "fallback_meals");
        boolean standalone = Availability.isFallback(RegistryPerks.NOURISHING_MEAL);
        try {
            config.comfortFoodPercent = 100;
            // Measured, because cooking mods give vanilla stews other values.
            float plain = saturationFrom(helper, player, Items.RABBIT_STEW);
            grant(player, RegistryPerks.NOURISHING_MEAL);
            grant(player, RegistryPerks.COMFORT_FOOD);
            float snack = saturationFrom(helper, player, Items.COOKED_BEEF);
            check(player.hasEffect(MobEffects.POISON), "a steak is not a meal but cleared poison");
            check(Math.abs(snack - 12.8f) < 0.01f, "a steak gave bonus saturation: " + snack);
            float meal = saturationFrom(helper, player, Items.RABBIT_STEW);
            float expected = standalone ? Math.min(20.0f, plain * (1 + config.nourishingMealPercent / 100.0f)) : plain;
            check(Math.abs(meal - expected) < 0.01f, "rabbit stew gave " + meal + " saturation, expected " + expected);
            check(player.hasEffect(MobEffects.POISON) != standalone, "Comfort Food on a stew: " + !standalone);
        } finally {
            config.comfortFoodPercent = comfort;
        }
        helper.succeed();
    }

    /** A thrown Harming potion is vanilla's offensive spell; a sword hit is not one. */
    @GameTest(template = EMPTY)
    public static void vanillaMagicCarriesTheSpellPerks(GameTestHelper helper) {
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        int dodge = config.spellDodgePercent;
        ServerPlayer player = player(helper, "fallback_magic", RegistryPerks.SPELL_AMPLIFIER);
        LivingEntity target = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        LivingEntity witch = helper.spawn(EntityType.WITCH, new BlockPos(1, 2, 1));
        ThrownPotion potion = new ThrownPotion(helper.getLevel(), player);
        try {
            // Vanilla magic counts with a spell mod installed too; the mod only adds its own spells.
            float expected = 10.0f * (1 + config.spellAmplifierPercent / 100.0f);
            float spell = hurt(target, player.damageSources().indirectMagic(potion, player));
            float sword = hurt(target, player.damageSources().playerAttack(player));
            check(Math.abs(spell - expected) < 0.01f, "a thrown potion dealt " + spell + ", expected " + expected);
            check(sword == 10.0f, "Spell Amplifier raised a melee hit to " + sword);

            grant(player, RegistryPerks.SPELL_DODGE);
            config.spellDodgePercent = 100;
            var attack = witch.damageSources().indirectMagic(potion, witch);
            check(hurt(player, attack) == 0, "a witch's potion was not dodged");
            check(hurt(player, player.damageSources().magic()) > 0, "damage without an attacker, such as poison, was dodged");
        } finally {
            config.spellDodgePercent = dodge;
            target.discard();
            witch.discard();
            potion.discard();
        }
        helper.succeed();
    }

    /** The axe counts with and without a weapon mod; a sword never does. */
    @GameTest(template = EMPTY)
    public static void brutalSwingAlwaysCoversTheAxe(GameTestHelper helper) {
        ServerPlayer player = player(helper, "fallback_axe", RegistryPerks.BRUTAL_SWING);
        LivingEntity target = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        try {
            player.getInventory().setItem(player.getInventory().selected, new ItemStack(Items.IRON_AXE));
            float axe = hurt(target, player.damageSources().playerAttack(player));
            player.getInventory().setItem(player.getInventory().selected, new ItemStack(Items.IRON_SWORD));
            float sword = hurt(target, player.damageSources().playerAttack(player));
            float expected = 10.0f * (1 + HandlerCommonConfig.HANDLER.instance().brutalSwingPercent / 100.0f);
            check(Math.abs(axe - expected) < 0.01f && sword == 10.0f, "axe " + axe + ", sword " + sword + ", expected " + expected + " and 10");
        } finally {
            target.discard();
        }
        helper.succeed();
    }

    // -- Helpers ---------------------------------------------------------------------------------------

    @SafeVarargs
    private static ServerPlayer player(GameTestHelper helper, String name, DeferredHolder<Perk, Perk>... perks) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, name);
        mastered(player);
        for (DeferredHolder<Perk, Perk> perk : perks) grant(player, perk);
        return player;
    }

    private static void grant(ServerPlayer player, DeferredHolder<Perk, Perk> perk) {
        SkillCapability.get(player).setPerkRank(perk.get(), 1);
        check(perk.get().isEnabled(player), perk.get().getName() + " must work in every profile");
    }

    private static void fish(GameTestHelper helper, ServerPlayer player) {
        FishingHook hook = new FishingHook(player, helper.getLevel(), 0, 0);
        NeoForge.EVENT_BUS.post(new ItemFishedEvent(List.of(new ItemStack(Items.COD)), 1, hook));
        hook.discard();
        player.fishing = null;
    }

    /** Eats one item from a full food bar, so saturation is not capped below what is measured. */
    private static float saturationFrom(GameTestHelper helper, ServerPlayer player, Item food) {
        player.removeAllEffects();
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 600));
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(0);
        ItemStack stack = new ItemStack(food);
        ItemStack left = food.finishUsingItem(stack.copy(), helper.getLevel(), player);
        net.neoforged.neoforge.event.EventHooks.onItemUseFinish(player, stack, 0, left);
        return player.getFoodData().getSaturationLevel();
    }

    private static float hurt(LivingEntity target, net.minecraft.world.damagesource.DamageSource source) {
        RunicHurtEvent event = new RunicHurtEvent(target, source, 10.0f);
        NeoForge.EVENT_BUS.post(event);
        return event.isCanceled() ? 0 : event.getAmount();
    }
}
