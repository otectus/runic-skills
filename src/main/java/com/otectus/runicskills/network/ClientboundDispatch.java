package com.otectus.runicskills.network;

import com.otectus.runicskills.RunicSkills;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The physical-side boundary for clientbound payloads.
 *
 * <p>NeoForge registers every payload on both physical sides, so the handler given for a clientbound
 * payload is part of common code even though it only ever runs on a client. Naming a client class
 * from that handler would put it in a class the dedicated server loads; the JVM verifier can then
 * resolve it while checking the handler and fail the whole server ("Attempted to load class
 * net/minecraft/client/... for invalid dist DEDICATED_SERVER"), which is how the 2.4.x gun-firing
 * defect took Survival shooting down on dedicated servers. So every clientbound payload is registered
 * with {@link #route}, which knows no client type at all, and the client installs the real handler
 * ({@code client.network.ClientPayloadHandlers}) during its own construction.
 */
public final class ClientboundDispatch {
    @FunctionalInterface
    public interface Sink {
        void handle(CustomPacketPayload payload, IPayloadContext context);
    }

    private static volatile Sink sink;

    private ClientboundDispatch() {}

    /** Called once by the client entrypoint. */
    public static void install(Sink clientSink) {
        sink = clientSink;
    }

    public static void route(CustomPacketPayload payload, IPayloadContext context) {
        Sink current = sink;
        if (current == null) {
            // Only reachable if a clientbound payload arrives before client construction finished,
            // or on a server, where clientbound payloads are never received.
            RunicSkills.getLOGGER().debug("Dropped clientbound {} with no client handler installed", payload.type().id());
            return;
        }
        current.handle(payload, context);
    }
}
