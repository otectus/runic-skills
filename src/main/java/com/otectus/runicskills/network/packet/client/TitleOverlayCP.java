package com.otectus.runicskills.network.packet.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.network.ServerNetworking;
import com.otectus.runicskills.registry.RegistryTitles;
import com.otectus.runicskills.registry.title.Title;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
public class TitleOverlayCP implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<TitleOverlayCP> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(com.otectus.runicskills.RunicSkills.MOD_ID, "title_overlay_cp"));
    public static final StreamCodec<FriendlyByteBuf, TitleOverlayCP> STREAM_CODEC =
            StreamCodec.ofMember(TitleOverlayCP::toBytes, TitleOverlayCP::new);

    @Override
    public CustomPacketPayload.Type<TitleOverlayCP> type() {
        return TYPE;
    }

    public String title() {
        return this.title;
    }


    private final String title;

    public TitleOverlayCP(Title title) {
        this.title = title.getName();
    }

    public TitleOverlayCP(FriendlyByteBuf buffer) {
        this.title = buffer.readUtf();
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeUtf(this.title);
    }


    public static void send(Player player, Title title) {
        ServerNetworking.sendToPlayer(new TitleOverlayCP(title), (ServerPlayer) player);
    }
}


