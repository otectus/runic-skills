package com.otectus.runicskills.network.packet.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.otectus.runicskills.handler.HandlerConfigClient;
import com.otectus.runicskills.network.ServerNetworking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
public class PlayerMessagesCP implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<PlayerMessagesCP> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(com.otectus.runicskills.RunicSkills.MOD_ID, "player_messages_cp"));
    public static final StreamCodec<FriendlyByteBuf, PlayerMessagesCP> STREAM_CODEC =
            StreamCodec.ofMember(PlayerMessagesCP::toBytes, PlayerMessagesCP::new);

    @Override
    public CustomPacketPayload.Type<PlayerMessagesCP> type() {
        return TYPE;
    }

    public String message() {
        return this.message;
    }

    public int amount() {
        return this.amount;
    }


    private final String message;
    private final int amount;

    public PlayerMessagesCP(String perk, int amount) {
        this.message = perk;
        this.amount = amount;
    }

    public PlayerMessagesCP(FriendlyByteBuf buffer) {
        this.message = buffer.readUtf();
        this.amount = buffer.readInt();
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeUtf(this.message);
        buffer.writeInt(this.amount);
    }


    public static void send(Player player, String message, int amount) {
        ServerNetworking.sendToPlayer(new PlayerMessagesCP(message, amount), (ServerPlayer) player);
    }
}


