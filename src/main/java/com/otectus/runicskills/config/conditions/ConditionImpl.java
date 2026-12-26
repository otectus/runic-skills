package com.otectus.runicskills.config.conditions;

import com.otectus.runicskills.common.util.LogOnce;
import com.otectus.runicskills.config.models.TitleModel;
import net.minecraft.server.level.ServerPlayer;
import com.otectus.runicskills.registry.availability.FeatureAvailability;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import java.util.Locale;

public abstract class ConditionImpl<T> {

    private String _conditionName;
    public String getConditionName(){
        return _conditionName;
    }

    private T _processedValue;
    public T getProcessedValue(){
        return _processedValue;
    }
    public void setProcessedValue(T value)
    {
        _processedValue = value;
    }

    public ConditionImpl(String conditionName){
        _conditionName = conditionName;
    }

    /**
     * Reports a condition variable that names nothing on this server, once per session. Titles are
     * scanned every 200 ticks for every player, so a plain log line here repeats every ten seconds per
     * player for as long as, say, the mod that supplied an advancement stays uninstalled.
     */
    protected final void reportUnresolved(String value, String message, Object... args) {
        LogOnce.errorOnce("title-condition:" + _conditionName + ":" + value, message, args);
    }

    /**
     * Why nobody can meet this condition on this server, or {@code null}. A title that waits for a boss
     * from a mod that is not installed is withdrawn instead of being offered as a goal.
     */
    @Nullable
    public FeatureAvailability problem(String variable, String expected) {
        return null;
    }

    /** The {@link #problem} of a condition that counts something in a registry. */
    @Nullable
    protected static FeatureAvailability unlessRegistered(Registry<?> registry, String id) {
        ResourceLocation key = ResourceLocation.tryParse(id.toLowerCase(Locale.ROOT));
        return key != null && registry.containsKey(key) ? null : missing(id);
    }

    protected static FeatureAvailability missing(String id) {
        return FeatureAvailability.unavailable(FeatureAvailability.Reason.CONTENT_MISSING, id);
    }

    public abstract void ProcessVariable(String value, ServerPlayer serverPlayer);

    public abstract boolean MeetCondition(String value, TitleModel.EComparator comparator);
}
