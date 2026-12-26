package com.otectus.runicskills.config.conditions;

import com.otectus.runicskills.common.util.LogOnce;
import com.otectus.runicskills.config.models.TitleModel;
import net.minecraft.server.level.ServerPlayer;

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

    public abstract void ProcessVariable(String value, ServerPlayer serverPlayer);

    public abstract boolean MeetCondition(String value, TitleModel.EComparator comparator);
}
