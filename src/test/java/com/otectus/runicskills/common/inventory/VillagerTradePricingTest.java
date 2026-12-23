package com.otectus.runicskills.common.inventory;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.*;

class VillagerTradePricingTest {

    @Test
    void excludesOnlyExactNumismaticCurrencyIds() {
        assertTrue(VillagerTradePricing.isNumismaticCurrencyId(new ResourceLocation("numismaticoverhaul", "bronze_coin")));
        assertTrue(VillagerTradePricing.isNumismaticCurrencyId(new ResourceLocation("numismaticoverhaul", "silver_coin")));
        assertTrue(VillagerTradePricing.isNumismaticCurrencyId(new ResourceLocation("numismaticoverhaul", "gold_coin")));
        assertTrue(VillagerTradePricing.isNumismaticCurrencyId(new ResourceLocation("numismaticoverhaul", "money_bag")));

        // No broad namespace exclusion for non-currency items.
        assertFalse(VillagerTradePricing.isNumismaticCurrencyId(new ResourceLocation("numismaticoverhaul", "shop")));
        assertFalse(VillagerTradePricing.isNumismaticCurrencyId(new ResourceLocation("numismaticoverhaul", "inlaid_shop")));
        assertFalse(VillagerTradePricing.isNumismaticCurrencyId(new ResourceLocation("minecraft", "emerald")));
        assertFalse(VillagerTradePricing.isNumismaticCurrencyId(null));
    }

    @Test
    void stackCountCurrencyDiscountNeverForcesOneCoinFloorOrFreeTrade() {
        assertEquals(0, VillagerTradePricing.computeStackCountCurrencyDiscount(1, 0.50));
        assertEquals(0, VillagerTradePricing.computeStackCountCurrencyDiscount(5, 0.10));
        assertEquals(1, VillagerTradePricing.computeStackCountCurrencyDiscount(10, 0.10));
        assertEquals(1, VillagerTradePricing.computeStackCountCurrencyDiscount(2, 0.99));
        assertEquals(98, VillagerTradePricing.computeStackCountCurrencyDiscount(99, 2.0));
        assertEquals(0, VillagerTradePricing.computeStackCountCurrencyDiscount(50, 0.0));
        assertEquals(0, VillagerTradePricing.computeStackCountCurrencyDiscount(50, Double.NaN));
    }

    @Test
    void numismaticReputationFormulaAppliesBoundedProportionalDiscounts() {
        // 5 bronze @ 10% -> floor(0.5) = 0 -> no forced discount.
        assertTrue(VillagerTradePricing.computeDiscountedNumismaticReputation(5L, 0, 0.10).isEmpty());
        // 1 bronze -> never free.
        assertTrue(VillagerTradePricing.computeDiscountedNumismaticReputation(1L, 0, 0.50).isEmpty());
        // Sentinel -69420 -> respected and never altered.
        assertTrue(VillagerTradePricing.computeDiscountedNumismaticReputation(1000L, -69420, 0.25).isEmpty());

        // 10 bronze @ 10% -> 9 bronze.
        OptionalInt rep10 = VillagerTradePricing.computeDiscountedNumismaticReputation(10L, 0, 0.10);
        assertTrue(rep10.isPresent());
        assertEquals(9L, VillagerTradePricing.evalNumismaticDisplayedValue(10L, rep10.getAsInt()));

        // 1 silver (100 bronze) @ 10% -> 90 bronze.
        OptionalInt rep100 = VillagerTradePricing.computeDiscountedNumismaticReputation(100L, 0, 0.10);
        assertTrue(rep100.isPresent());
        assertEquals(90L, VillagerTradePricing.evalNumismaticDisplayedValue(100L, rep100.getAsInt()));

        // 1 silver (100 bronze) @ 5% -> 95 bronze.
        OptionalInt rep100_5 = VillagerTradePricing.computeDiscountedNumismaticReputation(100L, 0, 0.05);
        assertTrue(rep100_5.isPresent());
        assertEquals(95L, VillagerTradePricing.evalNumismaticDisplayedValue(100L, rep100_5.getAsInt()));

        // 10 silver (1000 bronze) @ 10% -> 9 silver (900 bronze).
        OptionalInt rep1000 = VillagerTradePricing.computeDiscountedNumismaticReputation(1000L, 0, 0.10);
        assertTrue(rep1000.isPresent());
        assertEquals(900L, VillagerTradePricing.evalNumismaticDisplayedValue(1000L, rep1000.getAsInt()));

        // 1 gold (10,000 bronze) @ 10% -> 90 silver (9,000 bronze).
        OptionalInt rep10000 = VillagerTradePricing.computeDiscountedNumismaticReputation(10_000L, 0, 0.10);
        assertTrue(rep10000.isPresent());
        assertEquals(9_000L, VillagerTradePricing.evalNumismaticDisplayedValue(10_000L, rep10000.getAsInt()));

        // 2 silver (200 bronze) @ 10% -> target 180, getClosest rounds 101..200 up to 200; must NOT over-discount to 100.
        assertTrue(VillagerTradePricing.computeDiscountedNumismaticReputation(200L, 0, 0.10).isEmpty());

        // Existing positive reputation + Hero of the Village (e.g. rep=20 on 100 bronze -> current=83; 10% off -> 75).
        long beforeHotv = VillagerTradePricing.evalNumismaticDisplayedValue(100L, 20);
        assertEquals(83L, beforeHotv);
        OptionalInt repHotv = VillagerTradePricing.computeDiscountedNumismaticReputation(100L, 20, 0.10);
        assertTrue(repHotv.isPresent());
        long afterHotv = VillagerTradePricing.evalNumismaticDisplayedValue(100L, repHotv.getAsInt());
        assertEquals(75L, afterHotv);

        // Extreme discount never drops below 1 bronze.
        OptionalInt repExtreme = VillagerTradePricing.computeDiscountedNumismaticReputation(50L, 0, 0.99);
        assertTrue(repExtreme.isPresent());
        assertTrue(VillagerTradePricing.evalNumismaticDisplayedValue(50L, repExtreme.getAsInt()) >= 1L);
    }
}
