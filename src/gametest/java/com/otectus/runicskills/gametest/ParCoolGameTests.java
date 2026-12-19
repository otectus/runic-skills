package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.integration.ParCoolPresence;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Conditional registration for ParCool 4.x Skill Tree integration GameTests.
 *
 * <p>Registered only when {@link ParCoolPresence#isSkillTreeSupported()} is true so the M0
 * (ParCool-absent) and ParCool 3.x runs never load {@code com.alrex} classes.
 */
@Mod.EventBusSubscriber(modid = RunicSkills.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ParCoolGameTests {

    private static final String[] TEST_CLASSES = {
            "com.otectus.runicskills.gametest.parcool.ParCoolIntegrationGameTest",
    };

    private ParCoolGameTests() {
    }

    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        if (!ParCoolPresence.isSkillTreeSupported()) return;
        for (String className : TEST_CLASSES) {
            try {
                event.register(Class.forName(className, true, ParCoolGameTests.class.getClassLoader()));
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(
                        "ParCool 4.x is loaded but gametest class " + className + " is missing", e);
            }
        }
    }
}
