package com.otectus.runicskills.network.packet.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.otectus.runicskills.network.ServerNetworking;
import io.netty.handler.codec.DecoderException;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
/**
 * Server → client packet for transient over-GUI denial banners (see {@link OverlayNoticeGui}).
 *
 * <p>Carries a translation {@code key} plus zero or more argument strings. Each argument is
 * itself treated as a translation key on the client and wrapped in {@link Component#translatable}
 * — translation falls back to the literal string for plain values (e.g. a numeric level), so the
 * same encoding works for both nested-key args (a school/skill name) and literal args. This keeps
 * localization client-side without serializing whole {@link Component} trees.
 */
public class NoticeOverlayCP implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<NoticeOverlayCP> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(com.otectus.runicskills.RunicSkills.MOD_ID, "notice_overlay_cp"));
    public static final StreamCodec<FriendlyByteBuf, NoticeOverlayCP> STREAM_CODEC =
            StreamCodec.ofMember(NoticeOverlayCP::toBytes, NoticeOverlayCP::new);

    @Override
    public CustomPacketPayload.Type<NoticeOverlayCP> type() {
        return TYPE;
    }

    public String key() {
        return this.key;
    }

    public String[] args() {
        return this.args;
    }


    /** Real notices carry 0-2 args; a count beyond this is a corrupt or hostile packet. */
    private static final int MAX_ARGS = 16;

    private final String key;
    private final String[] args;

    public NoticeOverlayCP(String key, String... args) {
        this.key = key;
        this.args = args;
    }

    public NoticeOverlayCP(FriendlyByteBuf buffer) {
        this.key = buffer.readUtf();
        int n = buffer.readVarInt();
        if (!com.otectus.runicskills.common.util.PacketBounds.isCountValid(n, MAX_ARGS)) {
            throw new DecoderException("NoticeOverlayCP: arg count out of range: " + n);
        }
        this.args = new String[n];
        for (int i = 0; i < n; i++) this.args[i] = buffer.readUtf();
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeUtf(this.key);
        buffer.writeVarInt(this.args.length);
        for (String arg : this.args) buffer.writeUtf(arg);
    }


    public static void send(Player player, String key, String... args) {
        if (player instanceof ServerPlayer serverPlayer) {
            ServerNetworking.sendToPlayer(new NoticeOverlayCP(key, args), serverPlayer);
        }
    }
}
