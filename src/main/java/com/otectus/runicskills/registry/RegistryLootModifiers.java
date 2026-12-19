package com.otectus.runicskills.registry;

import com.mojang.serialization.MapCodec;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.registry.loot.RunicLootModifier;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers the mod's global loot modifier.
 *
 * <p>Loot perks describe better results from a particular source, and by the time an item exists in
 * the world its loot table has already decided what it is — so the only place they can act is
 * inside loot generation. NeoForge exposes that through this registry; the modifier instance is
 * {@code data/runicskills/loot_modifiers/runic_loot.json}, enabled by
 * {@code data/neoforge/loot_modifiers/global_loot_modifiers.json}.
 */
public class RegistryLootModifiers {

    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS,
                    RunicSkills.MOD_ID);

    static {
        LOOT_MODIFIERS.register("runic_loot", RunicLootModifier.CODEC);
    }

    public static void load(IEventBus eventBus) {
        LOOT_MODIFIERS.register(eventBus);
    }
}
