package com.otectus.runicskills.integration.parcool;

import com.alrex.parcool.api.ParCoolAttributes;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.handler.HandlerResources;
import com.otectus.runicskills.registry.RegistrySkills;
import com.otectus.runicskills.registry.passive.Passive;
import net.minecraft.resources.ResourceLocation;

/**
 * Isolates ParCool attribute references for safe conditional passive registration.
 * Must ONLY be loaded when ParCool 4.x is present.
 */
public final class ParCoolPassiveHelper {

    private ParCoolPassiveHelper() {
    }

    public static Passive createMaxStaminaPassive() {
        ResourceLocation key = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "parcool_max_stamina");
        return new Passive(key, RegistrySkills.ENDURANCE::get,
                HandlerResources.create("textures/skill/endurance/passive_parcool_max_stamina.png"),
                ParCoolAttributes.MAX_STAMINA,
                "96a891fe-5919-418d-8205-f50464391562",
                HandlerCommonConfig.HANDLER.instance().parcoolMaxStaminaValue,
                HandlerCommonConfig.HANDLER.instance().parcoolMaxStaminaPassiveLevels);
    }

    public static Passive createStaminaRecoveryPassive() {
        ResourceLocation key = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "parcool_stamina_recovery");
        return new Passive(key, RegistrySkills.CONSTITUTION::get,
                HandlerResources.create("textures/skill/constitution/passive_parcool_stamina_recovery.png"),
                ParCoolAttributes.STAMINA_RECOVERY,
                "96a891fe-5919-418d-8205-f50464391563",
                HandlerCommonConfig.HANDLER.instance().parcoolStaminaRecoveryValue,
                HandlerCommonConfig.HANDLER.instance().parcoolStaminaRecoveryPassiveLevels);
    }

    public static Passive createFastRunSpeedPassive() {
        ResourceLocation key = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "parcool_fast_run_speed");
        return new Passive(key, RegistrySkills.DEXTERITY::get,
                HandlerResources.create("textures/skill/dexterity/passive_parcool_fast_run_speed.png"),
                ParCoolAttributes.FAST_RUN_SPEED,
                "96a891fe-5919-418d-8205-f50464391564",
                HandlerCommonConfig.HANDLER.instance().parcoolFastRunSpeedValue,
                HandlerCommonConfig.HANDLER.instance().parcoolFastRunSpeedPassiveLevels);
    }
}
