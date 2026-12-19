package com.otectus.runicskills.common.util;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/**
 * Reads and writes another mod's data component without linking that mod's classes.
 *
 * <p>Several API-free adapters edited a third-party mod's per-stack NBT by key on 1.20.1 (Overgeared's
 * {@code ForgingQuality} string, its blueprint {@code Uses} counter). In 1.21 those values are typed
 * components whose Java types belong to the other mod. Every persistent component carries its own
 * codec, so the value can be read as the same NBT its owner saves, changed, and decoded back through
 * that codec: the owner's own validation runs, nothing of this mod names the owner's types, and a value
 * the codec rejects is left untouched rather than replaced with a guess.
 */
public final class ForeignComponents {
    private ForeignComponents() {}

    @Nullable
    private static DataComponentType<?> type(ResourceLocation id) {
        return BuiltInRegistries.DATA_COMPONENT_TYPE.get(id);
    }

    /** The component's current value in its saved form, or {@code null} if absent, unregistered or transient. */
    @Nullable
    public static Tag read(ItemStack stack, ResourceLocation id, HolderLookup.Provider registries) {
        if (stack == null || stack.isEmpty()) return null;
        DataComponentType<?> type = type(id);
        return type == null ? null : encode(stack, type, registries);
    }

    @Nullable
    private static <T> Tag encode(ItemStack stack, DataComponentType<T> type, HolderLookup.Provider registries) {
        T value = stack.get(type);
        if (value == null || type.codec() == null) return null;
        return type.codec().encodeStart(RegistryOps.create(NbtOps.INSTANCE, registries), value).result().orElse(null);
    }

    /**
     * Replaces the component with {@code saved} decoded through its owner's codec.
     *
     * @return whether the stack was changed; false when the component is unknown, transient, or the
     *         owner's codec rejects the value
     */
    public static boolean write(ItemStack stack, ResourceLocation id, Tag saved, HolderLookup.Provider registries) {
        if (stack == null || stack.isEmpty() || saved == null) return false;
        DataComponentType<?> type = type(id);
        return type != null && decodeInto(stack, type, saved, registries);
    }

    private static <T> boolean decodeInto(ItemStack stack, DataComponentType<T> type, Tag saved, HolderLookup.Provider registries) {
        if (type.codec() == null) return false;
        var decoded = type.codec().parse(RegistryOps.create(NbtOps.INSTANCE, registries), saved).result();
        if (decoded.isEmpty()) return false;
        stack.set(type, decoded.get());
        return true;
    }
}
