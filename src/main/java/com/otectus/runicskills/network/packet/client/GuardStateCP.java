package com.otectus.runicskills.network.packet.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.otectus.runicskills.integration.common.GuardBudget;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import java.util.UUID;
/** Presentation only; UUID prevents a reused network entity id from inheriting old Guard. */
public record GuardStateCP(int entityId, UUID uuid, float points, int ticks) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<GuardStateCP> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(com.otectus.runicskills.RunicSkills.MOD_ID, "guard_state_cp"));
    public static final StreamCodec<FriendlyByteBuf, GuardStateCP> STREAM_CODEC =
            StreamCodec.ofMember(GuardStateCP::toBytes, GuardStateCP::new);

    @Override
    public CustomPacketPayload.Type<GuardStateCP> type() {
        return TYPE;
    }

    public GuardStateCP {
        if (uuid == null || !Float.isFinite(points) || points < 0 || points > GuardBudget.MAX_POINTS
                || ticks < 0 || ticks > GuardBudget.MAX_TICKS || (points == 0) != (ticks == 0))
            throw new DecoderException("Invalid Guard state");
    }
    public GuardStateCP(FriendlyByteBuf buf) { this(buf.readVarInt(), buf.readUUID(), buf.readFloat(), buf.readVarInt()); }
    public void toBytes(FriendlyByteBuf buf) { buf.writeVarInt(entityId); buf.writeUUID(uuid); buf.writeFloat(points); buf.writeVarInt(ticks); }
}
