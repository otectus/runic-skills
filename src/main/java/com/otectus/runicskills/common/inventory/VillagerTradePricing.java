package com.otectus.runicskills.common.inventory;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;

import java.lang.reflect.Method;
import java.util.OptionalInt;

/**
 * Pure trade-discount pricing math and reflection bridge for optional currency forks
 * (Numismatic Overhaul: Reforged Again 2.0.0/2.0.1 and Neoforged 4.0.0 on NeoForge 1.21.1).
 *
 * <p>No optional-mod class is imported or referenced directly. When a fork mixes
 * {@code TradeOfferMixin} into {@link MerchantOffer} (as Neoforged 4.0.0 does), its
 * {@code adjustFirstStack} hook replaces {@code getCostA()} based on {@code numismatic$reputation}
 * rather than vanilla's {@code specialPriceDiff}. This helper inspects the active
 * {@link MerchantOffer} reflectively, respects the {@code -69420} sentinel, applies the fork's
 * exact reputation formula and single-stack denomination rounding, and falls back to bounded
 * stack-count discounts on forks without {@code TradeOfferMixin} (Reforged Again 2.0.0/2.0.1).
 */
public final class VillagerTradePricing {
    /** Sentinel used by Numismatic Overhaul's TradeOfferMixin to skip price adjustment. */
    public static final int NUMISMATIC_NO_ADJUST_SENTINEL = -69420;
    public static final long NUMISMATIC_MAX_VALUE = 990_000L;

    private static final int MAX_SEARCH_REPUTATION = 100_000;

    private static volatile boolean reflectionResolved;
    private static volatile Method getReputationMethod;
    private static volatile Method setReputationMethod;

    private VillagerTradePricing() {}

    /** True for the four Numismatic Overhaul currency items only (no broad namespace exclusion). */
    public static boolean isNumismaticCurrency(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return isNumismaticCurrencyId(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public static boolean isNumismaticCurrencyId(ResourceLocation id) {
        if (id == null || !"numismaticoverhaul".equals(id.getNamespace())) return false;
        String path = id.getPath();
        return "bronze_coin".equals(path)
                || "silver_coin".equals(path)
                || "gold_coin".equals(path)
                || "money_bag".equals(path);
    }

    /**
     * Proportional integer discount for ordinary stack-count currency (forks without
     * {@code TradeOfferMixin}). Never forces a 1-coin floor and never drops price below 1.
     */
    public static int computeStackCountCurrencyDiscount(int baseCount, double pct) {
        if (baseCount <= 1 || !Double.isFinite(pct) || pct <= 0.0D) return 0;
        double clamped = Math.min(pct, 0.999999D);
        int raw = (int) Math.floor(baseCount * clamped);
        if (raw <= 0) return 0;
        return Math.min(raw, baseCount - 1);
    }

    /**
     * Exact reproduction of Numismatic Overhaul {@code TradeOfferMixin.adjustFirstStack} raw value
     * computation (verified against NeoForge Neoforged 4.0.0 and Forge Reforged Again 2.0.0-2.0.2).
     */
    public static long evalNumismaticRawValue(long baseValue, int reputation) {
        if (baseValue <= 0L) return 0L;
        if (reputation == NUMISMATIC_NO_ADJUST_SENTINEL) return baseValue;
        long adjusted;
        if (reputation < 0) {
            adjusted = (long) ((double) baseValue
                    + (double) Math.abs(reputation) * (double) Math.abs(baseValue) * 0.02D);
        } else {
            adjusted = (long) Math.max(1.0F,
                    (float) baseValue - (float) Math.abs(baseValue)
                            * ((float) reputation / ((float) reputation + 100.0F)));
        }
        return Math.min(adjusted, NUMISMATIC_MAX_VALUE);
    }

    /** Exact reproduction of {@code CurrencyHelper.getClosest(long)}'s bronze-equivalent value. */
    public static long evalNumismaticClosestValue(long rawBronzeValue) {
        if (rawBronzeValue <= 0L) return 0L;
        long gold = rawBronzeValue / 10_000L;
        long rem = rawBronzeValue % 10_000L;
        long silver = rem / 100L;
        long bronze = rem % 100L;

        if (silver > 0L) {
            silver += (long) Math.ceil(bronze / 100.0D);
            bronze = 0L;
        }
        if (gold > 0L) {
            gold += (long) Math.ceil(silver / 100.0D);
            silver = 0L;
        }
        if (gold > 0L) {
            return Math.min(gold, 99L) * 10_000L;
        }
        if (silver > 0L) {
            if (silver >= 100L) {
                return (silver / 100L + (silver % 100L > 0L ? 1L : 0L)) * 10_000L;
            }
            return silver * 100L;
        }
        return Math.min(bronze, 99L);
    }

    /** Displayed and charged bronze-equivalent value produced by {@code TradeOfferMixin.getCostA()}. */
    public static long evalNumismaticDisplayedValue(long baseValue, int reputation) {
        if (baseValue <= 0L) return 0L;
        if (reputation == NUMISMATIC_NO_ADJUST_SENTINEL) return baseValue;
        return evalNumismaticClosestValue(evalNumismaticRawValue(baseValue, reputation));
    }

    /**
     * Computes a replacement {@code numismatic$reputation} applying a proportional discount
     * {@code pct} on top of {@code currentRep} without forcing fractional-coin discounts or
     * dropping below 1 bronze.
     */
    public static OptionalInt computeDiscountedNumismaticReputation(long baseValue, int currentRep, double pct) {
        if (baseValue <= 1L || currentRep == NUMISMATIC_NO_ADJUST_SENTINEL
                || !Double.isFinite(pct) || pct <= 0.0D) {
            return OptionalInt.empty();
        }
        double clampedPct = Math.min(pct, 0.99D);
        long currentDisplayed = evalNumismaticDisplayedValue(baseValue, currentRep);
        if (currentDisplayed <= 1L) return OptionalInt.empty();
        long bronzeDiscount = (long) Math.floor(currentDisplayed * clampedPct);
        if (bronzeDiscount < 1L) return OptionalInt.empty();
        long targetMin = Math.max(1L, currentDisplayed - bronzeDiscount);

        int low = currentRep + 1;
        int high = Math.max(currentRep + 1, MAX_SEARCH_REPUTATION);
        if (evalNumismaticDisplayedValue(baseValue, high) >= currentDisplayed) {
            return OptionalInt.empty();
        }

        int lo = low;
        int hi = high;
        int bestRep = Integer.MIN_VALUE;
        while (lo <= hi) {
            int mid = lo + ((hi - lo) >>> 1);
            long val = evalNumismaticDisplayedValue(baseValue, mid);
            if (val >= targetMin) {
                bestRep = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        if (bestRep == Integer.MIN_VALUE) return OptionalInt.empty();
        long achieved = evalNumismaticDisplayedValue(baseValue, bestRep);
        if (achieved >= currentDisplayed || achieved < 1L) {
            return OptionalInt.empty();
        }
        lo = low;
        hi = bestRep;
        while (lo < hi) {
            int mid = lo + ((hi - lo) >>> 1);
            if (evalNumismaticDisplayedValue(baseValue, mid) <= achieved) {
                hi = mid;
            } else {
                lo = mid + 1;
            }
        }
        return OptionalInt.of(lo);
    }

    /** True when the installed Numismatic Overhaul fork mixes reputation hooks into {@link MerchantOffer}. */
    public static boolean hasNumismaticTradeOfferBridge() {
        resolveReflection();
        return getReputationMethod != null && setReputationMethod != null;
    }

    public static OptionalInt getOfferReputation(MerchantOffer offer) {
        if (offer == null) return OptionalInt.empty();
        resolveReflection();
        Method getter = getReputationMethod;
        if (getter == null) return OptionalInt.empty();
        try {
            Object value = getter.invoke(offer);
            if (value instanceof Integer rep) return OptionalInt.of(rep);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Fall back safely.
        }
        return OptionalInt.empty();
    }

    public static boolean setOfferReputation(MerchantOffer offer, int reputation) {
        if (offer == null) return false;
        resolveReflection();
        Method setter = setReputationMethod;
        if (setter == null) return false;
        try {
            setter.invoke(offer, reputation);
            return true;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    /** Reads the bronze-equivalent value of a Numismatic currency stack reflectively. */
    public static long readCurrencyStackValue(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0L;
        Item item = stack.getItem();
        try {
            Method getValue = item.getClass().getMethod("getValue", ItemStack.class);
            Object result = getValue.invoke(item, stack);
            if (result instanceof Number num) {
                long v = num.longValue();
                if (v > 0L) return v;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Fallback below.
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (id == null || !"numismaticoverhaul".equals(id.getNamespace())) return 0L;
        return switch (id.getPath()) {
            case "bronze_coin" -> (long) stack.getCount();
            case "silver_coin" -> (long) stack.getCount() * 100L;
            case "gold_coin" -> (long) stack.getCount() * 10_000L;
            default -> 0L;
        };
    }

    private static void resolveReflection() {
        if (reflectionResolved) return;
        Method getter = null;
        Method setter = null;
        try {
            getter = MerchantOffer.class.getMethod("numismatic$getReputation");
            setter = MerchantOffer.class.getMethod("numismatic$setReputation", int.class);
        } catch (NoSuchMethodException | SecurityException ignored) {
            getter = null;
            setter = null;
        }
        getReputationMethod = getter;
        setReputationMethod = setter;
        reflectionResolved = true;
    }
}
