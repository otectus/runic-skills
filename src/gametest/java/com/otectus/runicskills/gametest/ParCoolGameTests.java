package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.integration.ParCoolPresence;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Conditional registration for ParCool 3.4.3.3 and 4.0.2.0 integration GameTests.
 *
 * <p>Selects the version-matched GameTest class so M0 (ParCool-absent), ParCool 3.4.3.3, and
 * ParCool 4.0.2.0 runs never load classes from an absent or different ParCool version.
 */
@Mod.EventBusSubscriber(modid = RunicSkills.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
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
        String[] selected = ParCoolPresence.isSkillTreeSupported() ? V4_TEST_CLASSES
                : ParCoolPresence.isV3Supported() ? V3_TEST_CLASSES
                : null;
        if (selected == null) return;
        for (String className : selected) {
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
