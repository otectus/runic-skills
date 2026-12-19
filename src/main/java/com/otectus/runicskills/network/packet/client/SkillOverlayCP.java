package com.otectus.runicskills.network.packet.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.otectus.runicskills.network.ServerNetworking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
public class SkillOverlayCP implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SkillOverlayCP> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(com.otectus.runicskills.RunicSkills.MOD_ID, "skill_overlay_cp"));
    public static final StreamCodec<FriendlyByteBuf, SkillOverlayCP> STREAM_CODEC =
            StreamCodec.ofMember(SkillOverlayCP::toBytes, SkillOverlayCP::new);

    @Override
    public CustomPacketPayload.Type<SkillOverlayCP> type() {
        return TYPE;
    }

    public String skill() {
        return this.skill;
    }


    private final String skill;

    public SkillOverlayCP(String skill) {
        this.skill = skill;
    }

    public SkillOverlayCP(FriendlyByteBuf buffer) {
        this.skill = buffer.readUtf();
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeUtf(this.skill);
    }


    public static void send(Player player, String skill) {
        ServerNetworking.sendToPlayer(new SkillOverlayCP(skill), (ServerPlayer) player);
    }
}


