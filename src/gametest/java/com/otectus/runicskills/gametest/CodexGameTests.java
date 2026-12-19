package com.otectus.runicskills.gametest;

import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;

import net.neoforged.fml.common.EventBusSubscriber;
/**
 * Conditional registration for the Apprentice's Codex gametests.
 *
 * <p>The classes under {@code gametest/codex/} deliberately carry no {@code @GameTestHolder}: Forge's
 * annotation scan loads every holder unconditionally, and loading these in a run without Codex would
 * resolve {@code jp.aquafactory} types that are not on the classpath and fail the whole batch before
 * a test executed. Because the annotation is absent, each {@code @GameTest} in them states
 * {@code templateNamespace} itself.
 */
@EventBusSubscriber(modid = "runicskills")
public final class CodexGameTests {

    private CodexGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) throws ClassNotFoundException {
        if (!ModList.get().isLoaded("apprenticecodex")) return;
        event.register(Class.forName("com.otectus.runicskills.gametest.codex.CodexLedgerGameTest"));
        event.register(Class.forName("com.otectus.runicskills.gametest.codex.CodexEquipmentGameTest"));
        event.register(Class.forName("com.otectus.runicskills.gametest.codex.CodexWorkstationGameTest"));
        event.register(Class.forName("com.otectus.runicskills.gametest.codex.CodexDispenserGameTest"));
        event.register(Class.forName("com.otectus.runicskills.gametest.codex.CodexSpellgunGameTest"));
    }
}
