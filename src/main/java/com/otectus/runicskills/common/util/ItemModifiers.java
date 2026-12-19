package com.otectus.runicskills.common.util;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * Item attribute modifiers in the data-component era.
 *
 * <p>1.20.1's {@code Item#getDefaultAttributeModifiers(slot)} was the item type's own modifiers,
 * before stack NBT and before Forge's modifier event. In 1.21 an item type declares them as a default
 * {@code minecraft:attribute_modifiers} component (swords and tools do this through
 * {@code Item.Properties#attributes}); NeoForge keeps a stack-sensitive
 * {@code Item#getDefaultAttributeModifiers(ItemStack)} for items that compute theirs. This reads the
 * type's default component first and falls back to that method, which is the same order NeoForge's
 * {@code IItemStackExtension#getAttributeModifiers} uses, but without the stack's own patch and
 * without the modifier event, so it answers the 1.20.1 question.
 */
public final class ItemModifiers {
    private ItemModifiers() {}

    public static ItemAttributeModifiers defaults(ItemStack stack) {
        if (stack.isEmpty()) return ItemAttributeModifiers.EMPTY;
        ItemAttributeModifiers declared = stack.getItem().components()
                .getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        return declared.modifiers().isEmpty() ? stack.getItem().getDefaultAttributeModifiers(stack) : declared;
    }

    /** Whether the item type's default modifiers give {@code attribute} anything in {@code slot}. */
    public static boolean defaultGrants(ItemStack stack, EquipmentSlot slot, Holder<Attribute> attribute) {
        boolean[] found = {false};
        defaults(stack).forEach(slot, (holder, modifier) -> {
            if (holder.is(attribute)) found[0] = true;
        });
        return found[0];
    }
}
