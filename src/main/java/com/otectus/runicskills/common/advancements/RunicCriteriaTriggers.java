package com.otectus.runicskills.common.advancements;

import com.otectus.runicskills.RunicSkills;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Runic Skills' advancement criteria (§14.5), as entries of the vanilla trigger-type registry.
 *
 * <p>On 1.20.1 {@code CriteriaTriggers} was a plain map filled from a static initialiser, so the
 * Forge line wrote into it from enqueued common-setup work. 1.21 made it a registry, so these are
 * registered like any other content, on the MOD bus. The ids are unchanged.
 */
public final class RunicCriteriaTriggers {

    private RunicCriteriaTriggers() {
    }

    private static final DeferredRegister<CriterionTrigger<?>> TRIGGERS =
            DeferredRegister.create(Registries.TRIGGER_TYPE, RunicSkills.MOD_ID);

    public static final DeferredHolder<CriterionTrigger<?>, RunicItemTrigger> TINKER_ASSEMBLY =
            TRIGGERS.register("tinker_assembly", RunicItemTrigger::new);

    public static final DeferredHolder<CriterionTrigger<?>, RunicItemTrigger> TINKER_PAID_REPAIR =
            TRIGGERS.register("tinker_paid_repair", RunicItemTrigger::new);

    public static final DeferredHolder<CriterionTrigger<?>, RunicItemTrigger> GREAT_WORK =
            TRIGGERS.register("great_work", RunicItemTrigger::new);

    public static void load(IEventBus modBus) {
        TRIGGERS.register(modBus);
    }
}
