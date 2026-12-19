package com.otectus.runicskills.common.util;

import net.minecraft.world.food.FoodProperties;

/**
 * Food numbers in the units the code that consumes them expects.
 *
 * <p>1.20.1's {@code FoodProperties} carried a saturation <em>modifier</em>, and
 * {@code FoodData#eat(int, float)} still takes one; 1.21's record carries the absolute saturation a
 * food restores ({@code nutrition * modifier * 2}). This converts back, so a bonus computed as "the
 * food's own saturation ratio" means the same thing it did.
 */
public final class FoodValues {
    private FoodValues() {}

    /** Whether the item is a food by default: 1.20.1's {@code Item#isEdible()}. */
    public static boolean isFood(net.minecraft.world.item.Item item) {
        return item != null && item.components().has(net.minecraft.core.component.DataComponents.FOOD);
    }

    public static float saturationModifier(FoodProperties food) {
        if (food.nutrition() <= 0) return 0.0F;
        return food.saturation() / (food.nutrition() * 2.0F);
    }
}
