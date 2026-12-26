package com.otectus.runicskills.config.conditions;

import com.otectus.runicskills.config.models.TitleModel;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;
import com.otectus.runicskills.registry.availability.FeatureAvailability;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

public class AdvancementCondition extends ConditionImpl<Boolean> {

    public AdvancementCondition(){
        super("Advancement");
    }

    @Override
    public FeatureAvailability problem(String variable, String expected) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        ResourceLocation id = ResourceLocation.tryParse(variable);
        if (server == null) return null;
        return id != null && find(server, variable, id) != null ? null : missing(variable);
    }

    @Nullable
    private static AdvancementHolder find(MinecraftServer server, String value, ResourceLocation id) {
        AdvancementHolder advancement = server.getAdvancements().get(id);
        // Old title files encoded '/' as '-'. Prefer the exact modern ID so valid
        // hyphens in a namespace/path survive; fall back only for a missing legacy ID.
        if (advancement == null && value.contains("-") && !value.contains("/")) {
            ResourceLocation legacyId = ResourceLocation.tryParse(value.replace("-", "/"));
            if (legacyId != null) advancement = server.getAdvancements().get(legacyId);
        }
        return advancement;
    }

    @Override
    public void ProcessVariable(String value, ServerPlayer serverPlayer) {
        // tryParse returns null (instead of throwing ResourceLocationException) on a malformed
        // advancement id, so a typo in a title condition can't crash title evaluation.
        ResourceLocation advancementId = ResourceLocation.tryParse(value);
        if (advancementId == null) {
            reportUnresolved(value, ">> Error! Advancement name {} is not a valid resource location!", value);
            setProcessedValue(false);
            return;
        }
        AdvancementHolder advancement = find(Objects.requireNonNull(serverPlayer.getServer()), value, advancementId);
        if (advancement == null){
            reportUnresolved(value, ">> Error! Advancement name {} not found!", value);
            setProcessedValue(false);
            return;
        }

        setProcessedValue(serverPlayer.getAdvancements().getOrStartProgress(advancement).isDone());
    }

    @Override
    public boolean MeetCondition(String value, TitleModel.EComparator comparator) {
        return getProcessedValue();
    }
}
