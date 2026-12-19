package com.otectus.runicskills.common.util;

import com.otectus.runicskills.RunicSkills;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Enchantment access for the data-driven enchantment registry.
 *
 * <p>Since 1.21 an enchantment is a datapack registry entry reached through a {@link Holder}, not a
 * static object: {@code Enchantments.FORTUNE} is only a {@link ResourceKey}, and the holder it names
 * comes from the registry access of the world in question (a datapack may remove or redefine it). So
 * every lookup takes the world it is asked in, resolves the key there, and treats an absent entry as
 * level zero rather than throwing during gameplay. Nothing here caches a holder across worlds.
 */
public final class Enchants {
    private Enchants() {}

    /** The holder {@code key} names in {@code access}, if that registry has it. */
    public static Optional<Holder.Reference<Enchantment>> holder(@Nullable HolderLookup.Provider access,
                                                                 ResourceKey<Enchantment> key) {
        if (access == null) return Optional.empty();
        return access.lookup(Registries.ENCHANTMENT).flatMap(lookup -> lookup.get(key));
    }

    /** The holder for {@code id} ({@code namespace:path}), if present; an unparseable id is absent. */
    public static Optional<Holder.Reference<Enchantment>> holder(@Nullable HolderLookup.Provider access, String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null) return Optional.empty();
        return holder(access, ResourceKey.create(Registries.ENCHANTMENT, location));
    }

    /** Level of {@code key} on {@code stack}, resolved in {@code context}'s world; 0 when absent. */
    public static int level(Entity context, ResourceKey<Enchantment> key, ItemStack stack) {
        return level(context.level().registryAccess(), key, stack);
    }

    public static int level(@Nullable HolderLookup.Provider access, ResourceKey<Enchantment> key, ItemStack stack) {
        if (stack.isEmpty()) return 0;
        return holder(access, key).map(h -> EnchantmentHelper.getItemEnchantmentLevel(h, stack)).orElse(0);
    }

    /** The enchantments on a stack (stored ones for books), as holder to level. */
    public static Map<Holder<Enchantment>, Integer> on(ItemStack stack) {
        Map<Holder<Enchantment>, Integer> out = new LinkedHashMap<>();
        ItemEnchantments enchantments = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            out.put(entry.getKey(), entry.getIntValue());
        }
        return out;
    }

    /**
     * Replaces the stack's enchantments (stored ones for a book) with {@code enchantments}, writing a
     * new component value; levels at or below zero remove the enchantment, as on 1.20.1.
     */
    public static void set(ItemStack stack, Map<Holder<Enchantment>, Integer> enchantments) {
        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (Map.Entry<Holder<Enchantment>, Integer> entry : enchantments.entrySet()) {
            if (entry.getValue() > 0) mutable.set(entry.getKey(), entry.getValue());
        }
        EnchantmentHelper.setEnchantments(stack, mutable.toImmutable());
    }

    public static boolean isCurse(Holder<Enchantment> enchantment) {
        return enchantment.is(EnchantmentTags.CURSE);
    }

    public static boolean isTreasure(Holder<Enchantment> enchantment) {
        return enchantment.is(EnchantmentTags.TREASURE);
    }

    /** Every enchantment {@code access} registers. */
    public static java.util.List<Holder.Reference<Enchantment>> all(@Nullable HolderLookup.Provider access) {
        if (access == null) return java.util.List.of();
        return access.lookup(Registries.ENCHANTMENT).map(lookup -> lookup.listElements().toList()).orElse(java.util.List.of());
    }

    /** The registry id of an enchantment holder, or {@code null} for a direct (unregistered) one. */
    @Nullable
    public static ResourceLocation id(Holder<Enchantment> enchantment) {
        return enchantment.unwrapKey().map(ResourceKey::location).orElse(null);
    }

    /**
     * Enchants {@code stack} the way the enchanting table would at {@code level}: from the
     * {@code #minecraft:in_enchanting_table} tag, which is what 1.20.1's
     * {@code enchantItem(random, stack, level, false)} meant by "no treasure enchantments".
     */
    public static ItemStack enchantLikeTable(RandomSource random, ItemStack stack, int level, RegistryAccess access) {
        Registry<Enchantment> registry = access.registryOrThrow(Registries.ENCHANTMENT);
        return EnchantmentHelper.enchantItem(random, stack, level, access, registry.getTag(EnchantmentTags.IN_ENCHANTING_TABLE));
    }

    /** The registry access of the running server, for code that has no entity at hand. */
    @Nullable
    public static RegistryAccess serverAccess() {
        return RunicSkills.server == null ? null : RunicSkills.server.registryAccess();
    }
}
