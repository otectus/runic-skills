package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.integration.ParCoolPresence;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * Conditional registration for ParCool 4.x Skill Tree integration GameTests.
 *
 * <p>Registered only when {@link ParCoolPresence#isSkillTreeSupported()} is true so the M0
 * (ParCool-absent) and ParCool 3.x runs never load {@code com.alrex} classes.
 */
@EventBusSubscriber(modid = RunicSkills.MOD_ID)
public final class ParCoolGameTests {

    private static final String[] V4_TEST_CLASSES = {
            "com.otectus.runicskills.gametest.parcool.ParCoolIntegrationGameTest",
    };

    private static final String[] V3_TEST_CLASSES = {
            "com.otectus.runicskills.gametest.parcool.ParCoolV3IntegrationGameTest",
    };

    private ParCoolGameTests() {
    }

    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        String[] activeClasses;
        if (ParCoolPresence.isSkillTreeSupported()) {
            activeClasses = V4_TEST_CLASSES;
        } else if (ParCoolPresence.isV3Supported()) {
            activeClasses = V3_TEST_CLASSES;
        } else {
            return;
        }
        for (String className : activeClasses) {
            try {
                event.register(Class.forName(className, true, ParCoolGameTests.class.getClassLoader()));
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(
                        "ParCool is loaded (" + ParCoolPresence.profile() + ") but gametest class "
                                + className + " is missing", e);
            }
        }
    }
}
