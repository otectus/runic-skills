package com.otectus.runicskills.integration.parcool;

import com.alrex.parcool.api.ParCoolAttributes;
import com.otectus.runicskills.integration.ParCoolPresence;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Isolates ParCool attribute references for conditional passive registration across ParCool
 * 3.4.3.3-NF and 4.0.2.0.
 *
 * <p>Direct references to v4's {@link ParCoolAttributes} live inside the lazy {@link V4} nested
 * class so the JVM never resolves {@code ParCoolAttributes} when running against ParCool 3.4.3.3-NF,
 * where {@code com.alrex.parcool.api.Attributes} registers {@code parcool:max_stamina} and
 * {@code parcool:stamina_recovery}.
 */
public final class ParCoolPassiveHelper {

    private ParCoolPassiveHelper() {
    }

    public static Holder<Attribute> getMaxStamina() {
        return ParCoolPresence.isSkillTreeSupported()
                ? V4.maxStamina()
                : DeferredHolder.create(Registries.ATTRIBUTE,
                        ResourceLocation.fromNamespaceAndPath(ParCoolPresence.MOD_ID, "max_stamina"));
    }

    public static Holder<Attribute> getStaminaRecovery() {
        return ParCoolPresence.isSkillTreeSupported()
                ? V4.staminaRecovery()
                : DeferredHolder.create(Registries.ATTRIBUTE,
                        ResourceLocation.fromNamespaceAndPath(ParCoolPresence.MOD_ID, "stamina_recovery"));
    }

    public static Holder<Attribute> getFastRunSpeed() {
        return V4.fastRunSpeed();
    }

    private static final class V4 {
        static Holder<Attribute> maxStamina() {
            return ParCoolAttributes.MAX_STAMINA;
        }

        static Holder<Attribute> staminaRecovery() {
            return ParCoolAttributes.STAMINA_RECOVERY;
        }

        static Holder<Attribute> fastRunSpeed() {
            return ParCoolAttributes.FAST_RUN_SPEED;
        }
    }
}
