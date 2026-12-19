package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * Registry holders for GameTests. Enchantments are data-driven in 1.21: {@code Enchantments.X} is a
 * key, and the holder it names belongs to the running server's registries, so tests resolve it there.
 */
public final class GameTestHolders {
    private GameTestHolders() {}

    public static Holder<Enchantment> enchantment(ResourceKey<Enchantment> key) {
        return RunicSkills.server.registryAccess().holderOrThrow(key);
    }

    /**
     * Runs a command and returns its result, 0 when it fails to parse or throws. 1.21's
     * {@code Commands#performPrefixedCommand} no longer returns the result the Forge line's tests read.
     */
    /**
     * An unexpected exception as an assertion that names where it was thrown: the GameTest reporter
     * logs only a failure's message, which for an index or null failure says nothing about its origin.
     */
    public static net.minecraft.gametest.framework.GameTestAssertException describe(Throwable failure) {
        StringBuilder where = new StringBuilder(String.valueOf(failure));
        StackTraceElement[] frames = failure.getStackTrace();
        for (int i = 0; i < Math.min(frames.length, 40); i++) where.append("\n    at ").append(frames[i]);
        return new net.minecraft.gametest.framework.GameTestAssertException(where.toString());
    }

    public static int command(net.minecraft.server.MinecraftServer server,
                              net.minecraft.commands.CommandSourceStack source, String command) {
        String line = command.startsWith("/") ? command.substring(1) : command;
        try {
            return server.getCommands().getDispatcher().execute(line, source);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException | RuntimeException failure) {
            return 0;
        }
    }
}
