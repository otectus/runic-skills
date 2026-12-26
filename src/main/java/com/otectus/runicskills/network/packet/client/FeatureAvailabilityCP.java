package com.otectus.runicskills.network.packet.client;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.network.ServerNetworking;
import com.otectus.runicskills.registry.availability.Availability;
import com.otectus.runicskills.registry.availability.FeatureAvailability;
import com.otectus.runicskills.registry.availability.FeatureKind;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Server → client: every feature that is not simply available, and why.
 *
 * <p>Sent at login, on a datapack reload and after a config reload. The client shows and predicts
 * from this table and never from its own mod list.
 */
public final class FeatureAvailabilityCP implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<FeatureAvailabilityCP> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "feature_availability_cp"));
    public static final StreamCodec<FriendlyByteBuf, FeatureAvailabilityCP> STREAM_CODEC =
            StreamCodec.ofMember(FeatureAvailabilityCP::toBytes, FeatureAvailabilityCP::new);

    /** Far above the built-in catalogue; stops a hostile server from making the client allocate. */
    static final int MAX_ENTRIES = 16384;
    static final int MAX_ARGS = 16;
    static final int MAX_ARG_LENGTH = 256;

    private final Map<Availability.Key, FeatureAvailability> table;

    public FeatureAvailabilityCP() {
        this(Availability.notNative());
    }

    public FeatureAvailabilityCP(List<Availability.Entry> entries) {
        Map<Availability.Key, FeatureAvailability> next = new HashMap<>();
        for (Availability.Entry entry : entries) next.put(entry.key(), entry.availability());
        this.table = next;
    }

    public FeatureAvailabilityCP(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        if (count < 0 || count > MAX_ENTRIES) throw new DecoderException("Feature availability count " + count);
        Map<Availability.Key, FeatureAvailability> next = new HashMap<>();
        for (int i = 0; i < count; i++) {
            Availability.Key key = new Availability.Key(buf.readEnum(FeatureKind.class), buf.readResourceLocation());
            FeatureAvailability.State state = buf.readEnum(FeatureAvailability.State.class);
            FeatureAvailability.Reason reason = buf.readEnum(FeatureAvailability.Reason.class);
            int args = buf.readVarInt();
            if (args < 0 || args > MAX_ARGS) throw new DecoderException("Feature availability argument count " + args);
            List<String> values = new ArrayList<>(args);
            for (int j = 0; j < args; j++) values.add(buf.readUtf(MAX_ARG_LENGTH));
            if (next.put(key, new FeatureAvailability(state, reason, values)) != null) {
                throw new DecoderException("Duplicate feature availability for " + key.id());
            }
        }
        this.table = next;
    }

    @Override
    public CustomPacketPayload.Type<FeatureAvailabilityCP> type() {
        return TYPE;
    }

    public void toBytes(FriendlyByteBuf buf) {
        int count = Math.min(table.size(), MAX_ENTRIES);
        buf.writeVarInt(count);
        int written = 0;
        for (Map.Entry<Availability.Key, FeatureAvailability> entry : table.entrySet()) {
            if (written++ >= count) break;
            FeatureAvailability availability = entry.getValue();
            buf.writeEnum(entry.getKey().kind());
            buf.writeResourceLocation(entry.getKey().id());
            buf.writeEnum(availability.state());
            buf.writeEnum(availability.reason());
            List<String> args = availability.args().size() > MAX_ARGS
                    ? availability.args().subList(0, MAX_ARGS) : availability.args();
            buf.writeVarInt(args.size());
            for (String arg : args) {
                buf.writeUtf(arg.length() > MAX_ARG_LENGTH ? arg.substring(0, MAX_ARG_LENGTH) : arg, MAX_ARG_LENGTH);
            }
        }
    }

    public Map<Availability.Key, FeatureAvailability> table() {
        return Map.copyOf(table);
    }

    public void handle(IPayloadContext context) {
        Availability.receive(table);
    }

    public static void sendToPlayer(ServerPlayer player) {
        ServerNetworking.sendToPlayer(new FeatureAvailabilityCP(), player);
    }
}
