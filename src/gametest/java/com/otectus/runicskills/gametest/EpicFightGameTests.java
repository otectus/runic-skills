package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.integration.EpicFightPresence;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * Conditional registration for Epic Fight (21.18.0) and triple-coexistence GameTests.
 *
 * <p>Registered only when {@link EpicFightPresence#isSupported()} is true so runs without Epic Fight
 * never load {@code yesman.epicfight} classes.
 */
@EventBusSubscriber(modid = RunicSkills.MOD_ID)
public final class EpicFightGameTests {

    private static final String[] TEST_CLASSES = {
            "com.otectus.runicskills.gametest.epicfight.EpicFightIntegrationGameTest",
    };

    private EpicFightGameTests() {
    }

    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        if (!EpicFightPresence.isSupported()) return;
        for (String className : TEST_CLASSES) {
            try {
                event.register(Class.forName(className, true, EpicFightGameTests.class.getClassLoader()));
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(
                        "Epic Fight is loaded (" + EpicFightPresence.profile() + ") but gametest class "
                                + className + " is missing", e);
            }
        }
    }
}
