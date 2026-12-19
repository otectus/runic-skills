package com.otectus.runicskills.network.packet.client;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.otectus.runicskills.integration.common.*;
import com.otectus.runicskills.integration.common.IntegrationAvailability.*;
import net.minecraft.network.FriendlyByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.EnumMap;
import java.util.Map;
/** Bounded server evidence for the same availability predicate used by gameplay. */
public final class IntegrationStatusCP implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<IntegrationStatusCP> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(com.otectus.runicskills.RunicSkills.MOD_ID, "integration_status_cp"));
    public static final StreamCodec<FriendlyByteBuf, IntegrationStatusCP> STREAM_CODEC =
            StreamCodec.ofMember(IntegrationStatusCP::toBytes, IntegrationStatusCP::new);

    @Override
    public CustomPacketPayload.Type<IntegrationStatusCP> type() {
        return TYPE;
    }

    private final Map<IntegrationModule, Evidence> evidence;
    public IntegrationStatusCP() { evidence = IntegrationRuntime.localEvidence(); }
    public IntegrationStatusCP(FriendlyByteBuf buf) {
        Map<IntegrationModule, Evidence> next = new EnumMap<>(IntegrationModule.class);
        for (IntegrationModule module : IntegrationModule.values()) {
            if (!buf.readBoolean()) continue;
            String version = buf.readUtf(128), sha256 = buf.readUtf(64);
            int count = buf.readVarInt();
            if (count < 0 || count > Capability.values().length) throw new DecoderException("Integration capability count");
            Map<Capability, String> entries = new EnumMap<>(Capability.class);
            for (int i = 0; i < count; i++) {
                Capability capability = buf.readEnum(Capability.class);
                if (entries.put(capability, buf.readUtf(512)) != null) throw new DecoderException("Duplicate capability");
            }
            next.put(module, new Evidence(version, sha256, entries));
        }
        evidence = Map.copyOf(next);
    }
    public void toBytes(FriendlyByteBuf buf) {
        for (IntegrationModule module : IntegrationModule.values()) {
            Evidence item = evidence.get(module);
            buf.writeBoolean(item != null);
            if (item == null) continue;
            buf.writeUtf(item.version(), 128); buf.writeUtf(item.sha256(), 64);
            buf.writeVarInt(item.capabilities().size());
            item.capabilities().forEach((capability, reason) -> { buf.writeEnum(capability); buf.writeUtf(reason, 512); });
        }
    }
    public void handle(IPayloadContext context) {

        IntegrationRuntime.receive(evidence);
    }
}
