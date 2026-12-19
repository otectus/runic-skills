package com.otectus.runicskills.validation;

import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.network.packet.client.SyncSkillCapabilityCP;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistrySkills;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;
import java.util.*;

import net.neoforged.neoforge.event.tick.ServerTickEvent;
/** Opt-in disposable server fixture. Never included in the distributable. */
@EventBusSubscriber(modid="runicskills_validation")
public final class Multiplayer220Checks {
    private static final Set<UUID> initialized = new HashSet<>(), ready = new HashSet<>();
    private static boolean reported;
    private static int ticks;
    private Multiplayer220Checks() {}
    /** -Drunicskills.multiplayerPhase=rejoin: the second session, after the server restarted. */
    private static boolean rejoin() { return "rejoin".equals(System.getProperty("runicskills.multiplayerPhase")); }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        if (!Boolean.getBoolean("runicskills.multiplayerValidation")) return;
        event.getDispatcher().register(Commands.literal("runic220ready").executes(context -> {
            var player = context.getSource().getPlayerOrException();
            int count = player.getGameProfile().getName().endsWith("1") ? 128 : 256;
            if (player.getInventory().getItem(0).getCount() != count || !player.containerMenu.getCarried().isEmpty())
                throw new IllegalStateException("Real client/server inventory diverged: " + player.getGameProfile().getName());
            ready.add(player.getUUID()); return 1;
        }));
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (!Boolean.getBoolean("runicskills.multiplayerValidation") || ++ticks%20 != 0) return;
        var server=event.getServer();
        for (var player : server.getPlayerList().getPlayers()) {
            if (!player.getGameProfile().getName().startsWith("R220Rank") || !initialized.add(player.getUUID())) continue;
            int rank=player.getGameProfile().getName().endsWith("1") ? 1 : 3;
            var cap=SkillCapability.get(player);
            if (rejoin()) {
                // After a server restart nothing is re-seeded: the rank, level and oversized stack
                // must have come back from the player's save, and the client re-receives them by packet.
                int level=com.otectus.runicskills.handler.HandlerCommonConfig.HANDLER.instance().skillMaxLevel;
                if (cap.getPerkRank(RegistryPerks.PACK_MULE.get())!=rank || cap.getSkillLevel(RegistrySkills.STRENGTH.get())!=level
                        || player.getInventory().getItem(0).getCount()!=64+64*rank)
                    throw new IllegalStateException("Restart lost saved state for "+player.getGameProfile().getName()+": rank "
                            +cap.getPerkRank(RegistryPerks.PACK_MULE.get())+", level "+cap.getSkillLevel(RegistrySkills.STRENGTH.get())
                            +", slot 0 "+player.getInventory().getItem(0));
                com.otectus.runicskills.RunicSkills.getLOGGER().info("RUNIC_220_MULTIPLAYER restored {} rank {} level {} count {} from disk",
                        player.getGameProfile().getName(), rank, level, player.getInventory().getItem(0).getCount());
                continue;
            }
            cap.setSkillLevel(RegistrySkills.STRENGTH.get(), com.otectus.runicskills.handler.HandlerCommonConfig.HANDLER.instance().skillMaxLevel);
            cap.setPerkRank(RegistryPerks.PACK_MULE.get(), rank);
            player.getInventory().clearContent(); player.containerMenu.setCarried(ItemStack.EMPTY);
            player.getInventory().setItem(0,new ItemStack(Items.STONE,64+64*rank));
            SyncSkillCapabilityCP.send(player); player.containerMenu.broadcastFullState();
        }
        if (!reported && ready.size()==2 && server.getPlayerList().getPlayerCount()==2) {
            reported=true;
            for (var player : server.getPlayerList().getPlayers()) {
                int count=player.getGameProfile().getName().endsWith("1") ? 128 : 256;
                if (player.getInventory().getItem(0).getCount()!=count) throw new IllegalStateException("Cross-player capacity leak");
            }
            server.getPlayerList().broadcastSystemMessage(Component.literal("RUNIC_220_MULTIPLAYER_PASS"),false);
            com.otectus.runicskills.RunicSkills.getLOGGER().info("RUNIC_220_MULTIPLAYER PASS two simultaneous real clients, ranks 1/3, native split/merge conserved 128/256{}",
                    rejoin() ? ", state restored from disk after a restart" : "");
        }
    }
}
