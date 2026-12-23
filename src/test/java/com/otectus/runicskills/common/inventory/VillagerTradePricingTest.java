package com.otectus.runicskills.common.inventory;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.*;

class VillagerTradePricingTest {

    @Test
    void excludesOnlyExactNumismaticCurrencyIds() {
        assertTrue(VillagerTradePricing.isNumismaticCurrencyId(ResourceLocation.fromNamespaceAndPath("numismaticoverhaul", "bronze_coin")));
        assertTrue(VillagerTradePricing.isNumismaticCurrencyId(ResourceLocation.fromNamespaceAndPath("numismaticoverhaul", "silver_coin")));
        assertTrue(VillagerTradePricing.isNumismaticCurrencyId(ResourceLocation.fromNamespaceAndPath("numismaticoverhaul", "gold_coin")));
        assertTrue(VillagerTradePricing.isNumismaticCurrencyId(ResourceLocation.fromNamespaceAndPath("numismaticoverhaul", "money_bag")));

        assertFalse(VillagerTradePricing.isNumismaticCurrencyId(ResourceLocation.fromNamespaceAndPath("numismaticoverhaul", "shop")));
        assertFalse(VillagerTradePricing.isNumismaticCurrencyId(ResourceLocation.fromNamespaceAndPath("minecraft", "emerald")));
        assertFalse(VillagerTradePricing.isNumismaticCurrencyId(null));
    }

    @Test
    void stackCountCurrencyDiscountNeverForcesOneCoinFloorOrFreeTrade() {
        assertEquals(0, VillagerTradePricing.computeStackCountCurrencyDiscount(1, 0.50));
        assertEquals(0, VillagerTradePricing.computeStackCountCurrencyDiscount(5, 0.10));
        assertEquals(1, VillagerTradePricing.computeStackCountCurrencyDiscount(10, 0.10));
        assertEquals(1, VillagerTradePricing.computeStackCountCurrencyDiscount(2, 0.99));
        assertEquals(98, VillagerTradePricing.computeStackCountCurrencyDiscount(99, 2.0));
    }

    @Test
    void numismaticReputationFormulaAppliesBoundedProportionalDiscounts() {
        assertTrue(VillagerTradePricing.computeDiscountedNumismaticReputation(5L, 0, 0.10).isEmpty());
        assertTrue(VillagerTradePricing.computeDiscountedNumismaticReputation(1L, 0, 0.50).isEmpty());
        assertTrue(VillagerTradePricing.computeDiscountedNumismaticReputation(1000L, -69420, 0.25).isEmpty());

        OptionalInt rep10 = VillagerTradePricing.computeDiscountedNumismaticReputation(10L, 0, 0.10);
        assertTrue(rep10.isPresent());
        assertEquals(9L, VillagerTradePricing.evalNumismaticDisplayedValue(10L, rep10.getAsInt()));

        OptionalInt rep100 = VillagerTradePricing.computeDiscountedNumismaticReputation(100L, 0, 0.10);
        assertTrue(rep100.isPresent());
        assertEquals(90L, VillagerTradePricing.evalNumismaticDisplayedValue(100L, rep100.getAsInt()));

        OptionalInt rep1000 = VillagerTradePricing.computeDiscountedNumismaticReputation(1000L, 0, 0.10);
        assertTrue(rep1000.isPresent());
        assertEquals(900L, VillagerTradePricing.evalNumismaticDisplayedValue(1000L, rep1000.getAsInt()));

        OptionalInt rep10000 = VillagerTradePricing.computeDiscountedNumismaticReputation(10_000L, 0, 0.10);
        assertTrue(rep10000.isPresent());
        assertEquals(9_000L, VillagerTradePricing.evalNumismaticDisplayedValue(10_000L, rep10000.getAsInt()));

        assertTrue(VillagerTradePricing.computeDiscountedNumismaticReputation(200L, 0, 0.10).isEmpty());

        OptionalInt repHotv = VillagerTradePricing.computeDiscountedNumismaticReputation(100L, 20, 0.10);
        assertTrue(repHotv.isPresent());
        assertEquals(75L, VillagerTradePricing.evalNumismaticDisplayedValue(100L, repHotv.getAsInt()));
    }
}
