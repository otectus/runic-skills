package com.otectus.runicskills.registry;

import com.otectus.runicskills.RunicSkills;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

public class RegistryItems {
    public static final DeferredRegister<Item> REGISTER = DeferredRegister.create(BuiltInRegistries.ITEM, RunicSkills.MOD_ID);

    public static final DeferredHolder<Item, Item> LEVELING_BOOK = REGISTER.register("leveling_book", () -> new Item(new Item.Properties()));

    public static void load(IEventBus eventBus) {
        REGISTER.register(eventBus);
    }
}


