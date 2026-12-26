package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.integration.EpicFightPresence;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Conditional registration for Epic Fight (20.15.5) and triple-coexistence GameTests.
 *
 * <p>Registered only when {@link EpicFightPresence#isSupported()} is true so runs without Epic Fight
 * never load {@code yesman.epicfight} classes.
 */
@Mod.EventBusSubscriber(modid = RunicSkills.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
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
