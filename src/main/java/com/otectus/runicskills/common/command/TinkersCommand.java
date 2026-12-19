package com.otectus.runicskills.common.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.otectus.runicskills.integration.OmittedIntegrations;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /skills tinkers ...} on the NeoForge 1.21.1 edition.
 *
 * <p>The Forge line's subcommands ({@code inspect}, {@code workshop focus|release}, {@code compat})
 * stay in the tree so scripts and documentation that name them still parse, but this edition omits the
 * Tinkers' Construct integration: Tinkers' has no NeoForge 1.21.1 release. Each subcommand says so,
 * with the reason, instead of acting on an integration that is not here.
 */
public final class TinkersCommand {

    private TinkersCommand() {
    }

    /** Returned rather than registered so it lands under the existing literal. */
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("tinkers")
                .executes(TinkersCommand::omitted)
                .then(Commands.literal("inspect").executes(TinkersCommand::omitted))
                .then(Commands.literal("workshop")
                        .then(Commands.literal("focus").executes(TinkersCommand::omitted))
                        .then(Commands.literal("release").executes(TinkersCommand::omitted)))
                .then(Commands.literal("compat").executes(TinkersCommand::omitted));
    }

    private static int omitted(CommandContext<CommandSourceStack> context) {
        context.getSource().sendSuccess(() -> Component.literal("Tinkers' Construct integration: EXCLUDED. "
                + OmittedIntegrations.TINKERS.reason()
                + " Saved Tinkers' perk ranks and Artifice Power loadouts are kept, dormant."), false);
        return 0;
    }
}
