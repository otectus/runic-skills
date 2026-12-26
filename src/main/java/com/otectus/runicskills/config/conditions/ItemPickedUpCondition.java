package com.otectus.runicskills.config.conditions;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;

import java.util.Optional;
import com.otectus.runicskills.registry.availability.FeatureAvailability;
import net.minecraft.core.registries.BuiltInRegistries;

public class ItemPickedUpCondition extends IntegerConditionImpl {

    public ItemPickedUpCondition(){
        super("ItemPickedUp");
    }

    @Override
    public FeatureAvailability problem(String variable, String expected) {
        return unlessRegistered(BuiltInRegistries.ITEM, variable);
    }

    @Override
    public void ProcessVariable(String value, ServerPlayer serverPlayer) {
        var optionalStat = Optional.ofNullable(ResourceLocation.tryParse(value.toLowerCase())).flatMap(Stats.ITEM_PICKED_UP.getRegistry()::getOptional).map(Stats.ITEM_PICKED_UP::get);
        if (optionalStat.isEmpty()) {
            reportUnresolved(value, ">> Error! Item name {} not found!", value);
            setProcessedValue(0);
            return;
        }

        setProcessedValue(serverPlayer.getStats().getValue(Stats.ITEM_PICKED_UP, optionalStat.get().getValue()));
    }

}
