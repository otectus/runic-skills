package com.otectus.runicskills.common.util;

import com.otectus.runicskills.RunicSkills;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * Per-stack data in the data-component era, for the code that used to read {@code ItemStack#getTag()}.
 *
 * <p>Two different needs used to share the tag:
 *
 * <ul>
 *   <li><b>Fingerprints.</b> Anvil rolls, quotes and caches hashed the whole tag because enchantments,
 *       names and durability all lived in it. A 1.21 stack's state is its component patch, and the
 *       patch's own {@code hashCode} hashes holders by identity, which differs between a dedicated
 *       server and its clients. {@link #componentsHash} encodes the patch first, so equal stacks hash
 *       equally on both sides, as a tag hash did.</li>
 *   <li><b>Runic-owned per-stack values.</b> Bonus stamps and markers this mod writes onto an item.
 *       They live in the {@code minecraft:custom_data} component, which is the documented home for
 *       arbitrary per-stack data and survives a codec round trip unchanged. Writes always replace the
 *       component value ({@link CustomData#update}), never mutate a shared default.</li>
 * </ul>
 */
public final class StackData {
    private StackData() {}

    /** A side-independent hash of the stack's component patch; 0 for an empty stack. */
    public static int componentsHash(ItemStack stack, @Nullable HolderLookup.Provider registries) {
        if (stack == null || stack.isEmpty()) return 0;
        DataComponentPatch patch = stack.getComponentsPatch();
        if (patch.isEmpty()) return 0;
        HolderLookup.Provider provider = registries != null ? registries
                : RunicSkills.server != null ? RunicSkills.server.registryAccess() : null;
        if (provider == null) return patch.size();
        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, provider);
        return DataComponentPatch.CODEC.encodeStart(ops, patch).result().map(Tag::hashCode).orElse(patch.size());
    }

    /**
     * Whether the stack carries any data beyond its item's defaults: the 1.21 reading of 1.20.1's
     * {@code hasTag()}. A freshly crafted plank has none; an enchanted, renamed, dyed or damaged item has
     * some, exactly as each of those had a tag before.
     */
    public static boolean hasData(ItemStack stack) {
        return stack != null && !stack.isEmpty() && !stack.getComponentsPatch().isEmpty();
    }

    /** The int stored under {@code key} in the stack's custom data, or {@code fallback}; allocation-free. */
    @SuppressWarnings("deprecation")
    public static int customInt(ItemStack stack, String key, int fallback) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return fallback;
        CompoundTag tag = data.getUnsafe();
        return tag.contains(key, Tag.TAG_INT) ? tag.getInt(key) : fallback;
    }

    /** The stack's custom data as a read-only copy; empty when it has none. */
    public static CompoundTag custom(ItemStack stack) {
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return data.copyTag();
    }

    /** Whether the stack's custom data carries {@code key}. */
    public static boolean hasCustom(ItemStack stack, String key) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains(key);
    }

    /** Edits the stack's custom data in place of the old {@code getOrCreateTag()} mutation. */
    public static void editCustom(ItemStack stack, Consumer<CompoundTag> edit) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, edit);
    }

    /**
     * The value of another mod's data component, looked up by registry id so this mod never links the
     * owner's classes; {@code null} when the component is not registered (the mod is absent) or unset.
     */
    @Nullable
    public static Object foreign(ItemStack stack, net.minecraft.resources.ResourceLocation componentId) {
        if (stack == null || stack.isEmpty()) return null;
        var type = net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE.get(componentId);
        return type == null ? null : stack.get(type);
    }

    /** Removes {@code key} from the stack's custom data, dropping the component when it empties. */
    public static void removeCustom(ItemStack stack, String key) {
        if (!hasCustom(stack, key)) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(key));
    }
}
