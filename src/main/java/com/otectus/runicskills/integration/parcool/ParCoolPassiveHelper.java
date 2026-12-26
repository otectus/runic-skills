package com.otectus.runicskills.integration.parcool;

import com.alrex.parcool.api.ParCoolAttributes;
import com.otectus.runicskills.integration.ParCoolPresence;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Objects;

/**
 * Isolates ParCool attribute references for conditional passive registration across ParCool 3.4.3.3
 * and 4.0.2.0.
 *
 * <p>Direct references to v4's {@link ParCoolAttributes} live inside the lazy {@link V4} nested
 * class so the JVM never resolves {@code ParCoolAttributes} when running against ParCool 3.4.3.3,
 * where {@code com.alrex.parcool.api.Attributes} registers {@code parcool:max_stamina} and
 * {@code parcool:stamina_recovery} in {@link ForgeRegistries#ATTRIBUTES}.
 */
public final class ParCoolPassiveHelper {

    private ParCoolPassiveHelper() {
    }

    public static Attribute getMaxStamina() {
        return ParCoolPresence.isSkillTreeSupported()
                ? V4.maxStamina()
                : requireV3Attribute("max_stamina");
    }

    public static Attribute getStaminaRecovery() {
        return ParCoolPresence.isSkillTreeSupported()
                ? V4.staminaRecovery()
                : requireV3Attribute("stamina_recovery");
    }

    public static Attribute getFastRunSpeed() {
        return V4.fastRunSpeed();
    }

    private static Attribute requireV3Attribute(String path) {
        ResourceLocation id = new ResourceLocation(ParCoolPresence.MOD_ID, path);
        return Objects.requireNonNull(ForgeRegistries.ATTRIBUTES.getValue(id),
                () -> "Expected ParCool 3.4.3.3 attribute " + id + " in ForgeRegistries.ATTRIBUTES");
    }

    private static final class V4 {
        static Attribute maxStamina() {
            return ParCoolAttributes.MAX_STAMINA.get();
        }

        static Attribute staminaRecovery() {
            return ParCoolAttributes.STAMINA_RECOVERY.get();
        }

        static Attribute fastRunSpeed() {
            return ParCoolAttributes.FAST_RUN_SPEED.get();
        }
    }
}
