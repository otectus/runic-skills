package com.otectus.runicskills.common.migration;

import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Turns item data written for Minecraft 1.20.1 into a 1.21.1 stack, through Minecraft's own data fixer.
 *
 * <p>1.20.1 described a stack as {@code {id, Count, tag}} with arbitrary NBT under {@code tag}; 1.21
 * describes it as {@code {id, count, components}}. Minecraft converts its own saved items when a world
 * is upgraded, but it does not know which other strings or compounds are items: a Treasure Hunter
 * config entry's {@code {...}} suffix, or an item a Forge save kept in Runic's own recovery list. Those
 * go through here, with the same fixer and the same rules, so an enchantment written as
 * {@code {Enchantments:[{id:"minecraft:sharpness",lvl:5s}]}} becomes the enchantment component it
 * would have become in a saved chest. Unknown root keys land in {@code minecraft:custom_data}, as they
 * do for Minecraft's own conversion.
 */
public final class LegacyItemData {
    /** Minecraft 1.20.1's data version: what every Forge-line Runic Skills save and config was written for. */
    public static final int MINECRAFT_1_20_1 = 3465;

    private LegacyItemData() {}

    /** The current data version, the fixer's target. */
    public static int currentDataVersion() {
        return SharedConstants.getCurrentVersion().getDataVersion().getVersion();
    }

    /**
     * {@code item} with a 1.20.1 {@code tag} compound applied, or empty when the fixed data does not
     * decode (an invalid enchantment id, a component value out of range).
     */
    public static Optional<ItemStack> withLegacyTag(Item item, CompoundTag legacyTag, int count,
                                                    HolderLookup.Provider registries) {
        CompoundTag legacy = new CompoundTag();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        legacy.putString("id", id.toString());
        legacy.putByte("Count", (byte) Math.max(1, Math.min(count, 64)));
        if (legacyTag != null && !legacyTag.isEmpty()) legacy.put("tag", legacyTag.copy());
        Optional<ItemStack> fixed = fromLegacyStack(legacy, registries);
        fixed.ifPresent(stack -> stack.setCount(count));
        return fixed;
    }

    /** A whole 1.20.1 {@code {id, Count, tag}} compound, fixed and decoded; empty when it does not decode. */
    public static Optional<ItemStack> fromLegacyStack(CompoundTag legacyStack, HolderLookup.Provider registries) {
        Dynamic<Tag> fixed = DataFixers.getDataFixer().update(References.ITEM_STACK,
                new Dynamic<>(NbtOps.INSTANCE, legacyStack.copy()), MINECRAFT_1_20_1, currentDataVersion());
        return ItemStack.parse(registries, fixed.getValue());
    }
}
