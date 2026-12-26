package com.otectus.runicskills.config.conditions;

import com.otectus.runicskills.config.models.TitleModel;
import net.minecraft.server.level.ServerPlayer;
import com.otectus.runicskills.registry.availability.FeatureAvailability;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public class DimensionCondition extends ConditionImpl<String> {

    public DimensionCondition(){
        super("Special");
    }

    @Override
    public FeatureAvailability problem(String variable, String expected) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.levelKeys().stream()
                .anyMatch(level -> level.location().toString().equalsIgnoreCase(expected))) return null;
        return missing(expected);
    }

    @Override
    public void ProcessVariable(String value, ServerPlayer serverPlayer) {
        setProcessedValue(serverPlayer.level().dimension().location().toString());
    }

    @Override
    public boolean MeetCondition(String value, TitleModel.EComparator comparator) {
        return getProcessedValue().equalsIgnoreCase(value);
    }
}
