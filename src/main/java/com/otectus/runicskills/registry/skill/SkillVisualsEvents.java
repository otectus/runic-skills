package com.otectus.runicskills.registry.skill;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.network.packet.client.SkillVisualsSyncCP;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

import net.neoforged.fml.common.EventBusSubscriber;
@EventBusSubscriber(modid = RunicSkills.MOD_ID)
public final class SkillVisualsEvents {
    private SkillVisualsEvents() {}
    @SubscribeEvent
    public static void sync(OnDatapackSyncEvent event) {
        if (event.getPlayer() != null) SkillVisualsSyncCP.sendToPlayer(event.getPlayer());
        else event.getPlayerList().getPlayers().forEach(SkillVisualsSyncCP::sendToPlayer);
    }
    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { SkillVisualsManager.clearServer(); }
}
