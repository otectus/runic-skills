package com.otectus.runicskills.registry;

import com.otectus.runicskills.RunicSkills;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

public class RegistrySounds {
    public static final DeferredRegister<SoundEvent> REGISTER = DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, RunicSkills.MOD_ID);

    public static DeferredHolder<SoundEvent, SoundEvent> LIMIT_BREAKER = REGISTER.register("mortal_strike", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "mortal_strike")));
    public static DeferredHolder<SoundEvent, SoundEvent> GAIN_TITLE = REGISTER.register("gain_title", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "gain_title")));

    public static void load(IEventBus eventBus) {
        REGISTER.register(eventBus);
    }
}


