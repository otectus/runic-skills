package com.otectus.runicskills.network.packet.common;

import com.otectus.runicskills.network.ServerNetworking;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.otectus.runicskills.integration.tide.TideJournal;
import com.otectus.runicskills.network.*;
import com.otectus.runicskills.network.packet.client.TideJournalCP;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
/** A bounded journal selection intent. The server supplies knowledge, conditions and progression. */
public record TideJournalSP(int request, ResourceLocation fish, int page, int filter, boolean select) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<TideJournalSP> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(com.otectus.runicskills.RunicSkills.MOD_ID, "tide_journal_sp"));
    public static final StreamCodec<FriendlyByteBuf, TideJournalSP> STREAM_CODEC =
            StreamCodec.ofMember(TideJournalSP::toBytes, TideJournalSP::new);

    @Override
    public CustomPacketPayload.Type<TideJournalSP> type() {
        return TYPE;
    }

    public TideJournalSP(FriendlyByteBuf buffer) {
        this(buffer.readVarInt(), fishId(buffer.readUtf(256)), buffer.readVarInt(), buffer.readUnsignedByte(), buffer.readBoolean());
        if (page < 0 || page > 512 || filter > 3) throw new io.netty.handler.codec.DecoderException("Invalid journal request");
    }
    /** A malformed id is a malformed packet: refused at decode, like every other bound here. */
    private static ResourceLocation fishId(String raw) {
        ResourceLocation id = ResourceLocation.tryParse(raw);
        if (id == null) throw new io.netty.handler.codec.DecoderException("Invalid journal fish id");
        return id;
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeVarInt(request); buffer.writeUtf(fish.toString(), 256); buffer.writeVarInt(page); buffer.writeByte(filter); buffer.writeBoolean(select);
    }
    public void handle(IPayloadContext context) {
var player = ServerNetworking.sender(context);
        if (player != null && PacketRateLimiter.allow(player, "tide_journal", 5)) ServerNetworking.sendToPlayer(new TideJournalCP(request, TideJournal.query(player, fish, page, filter, select)), player);
    }
}
