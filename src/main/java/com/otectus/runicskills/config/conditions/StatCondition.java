package com.otectus.runicskills.config.conditions;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;

import java.util.Optional;
import com.otectus.runicskills.registry.availability.FeatureAvailability;
import net.minecraft.core.registries.BuiltInRegistries;

public class StatCondition extends IntegerConditionImpl {

    public StatCondition(){
        super("Stat");
    }

    @Override
    public FeatureAvailability problem(String variable, String expected) {
        return unlessRegistered(BuiltInRegistries.CUSTOM_STAT, variable);
    }

    @Override
    public void ProcessVariable(String value, ServerPlayer serverPlayer) {
        var optionalStat = Optional.ofNullable(ResourceLocation.tryParse(value.toLowerCase())).flatMap(Stats.CUSTOM.getRegistry()::getOptional).map(Stats.CUSTOM::get);
        if (optionalStat.isEmpty()) {
            reportUnresolved(value, ">> Error! Stat name {} not found!", value);
            setProcessedValue(0);
            return;
        }

        setProcessedValue(serverPlayer.getStats().getValue(Stats.CUSTOM, optionalStat.get().getValue()));
    }

}
