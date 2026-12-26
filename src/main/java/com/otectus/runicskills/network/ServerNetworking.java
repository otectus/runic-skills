package com.otectus.runicskills.network;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.network.packet.client.*;
import com.otectus.runicskills.network.packet.common.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import javax.annotation.Nullable;

/**
 * Runic Skills' payload registry and send helpers.
 *
 * <h2>Protocol</h2>
 * The Forge line's protocol history ended at 19 (2.3.0 and 2.4.0). This edition is 20: the NeoForge
 * payload transport is not wire-compatible with Forge's {@code SimpleChannel} in any version, every
 * message is now a namespaced payload rather than an ordinal on one channel, and two obsolete messages
 * are gone ({@code GameplayConfigCP}, never sent since the snapshot moved into the first
 * {@link ConfigSyncCP} chunk, and the four Tinkers' workshop messages, whose integration this edition
 * omits). The registrar is <em>not</em> optional: a client without Runic Skills, or with another
 * protocol, is refused during negotiation. Optional content mods do not make this protocol optional.
 *
 * <h2>Threads</h2>
 * NeoForge runs payload handlers on the main thread by default, so handlers do their work directly;
 * none of them re-enqueues it.
 *
 * <h2>Sides</h2>
 * Serverbound payloads are handled by their own {@code handle(IPayloadContext)}. Every clientbound
 * payload is registered with {@link ClientboundDispatch#route}, which names no client class; the
 * client entrypoint installs the real handler.
 *
 * <h2>Size</h2>
 * NeoForge's documented custom-payload limits are 1 MiB clientbound and under 32 KiB serverbound.
 * {@link ConfigSyncCP} measures each encoded chunk against {@link #CLIENTBOUND_BUDGET_BYTES} before
 * sending; serverbound payloads carry intents with bounded strings, far below their limit.
 */
public final class ServerNetworking {
    /**
     * Revision 22 added the Epic Fight combat interoperability configuration fields (2.5.2). Revision
     * 23 adds {@link FeatureAvailabilityCP}, the server's answer for every perk, passive and Power
     * that is not simply available (2.5.3).
     */
    private static final String PROTOCOL_VERSION = "23";

    /** Encoded bytes a single clientbound payload may use, with headroom under NeoForge's 1 MiB. */
    public static final int CLIENTBOUND_BUDGET_BYTES = 1_000_000;

    private ServerNetworking() {}

    /** The protocol version in force, for diagnostics and the lock audit export. */
    public static String protocolVersion() {
        return PROTOCOL_VERSION;
    }

    /** Early configuration handshake payload ensuring client and server agree on stack provider before PLAY packets. */
    public record StackWireSyncPayload(String signature) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<StackWireSyncPayload> TYPE =
                new CustomPacketPayload.Type<>(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "stack_wire"));
        public static final StreamCodec<net.minecraft.network.FriendlyByteBuf, StackWireSyncPayload> STREAM_CODEC =
                StreamCodec.of((buf, payload) -> buf.writeUtf(payload.signature(), 128),
                        buf -> new StackWireSyncPayload(buf.readUtf(128)));

        @Override
        public CustomPacketPayload.Type<StackWireSyncPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);

        // Early configuration-phase negotiation of the active stack-representation provider:
        // NeoForge enforces matching required payload versions before PLAY-state item streams begin.
        PayloadRegistrar stackWireRegistrar = event.registrar(
                com.otectus.runicskills.common.inventory.StackRepresentationProvider.wireProtocolSignature());
        stackWireRegistrar.configurationBidirectional(StackWireSyncPayload.TYPE, StackWireSyncPayload.STREAM_CODEC,
                (payload, ctx) -> {});

        // Clientbound.
        toClient(registrar, ConfigSyncCP.TYPE, ConfigSyncCP.STREAM_CODEC);
        toClient(registrar, StackRequirementsCP.TYPE, StackRequirementsCP.STREAM_CODEC);
        toClient(registrar, SyncSkillCapabilityCP.TYPE, SyncSkillCapabilityCP.STREAM_CODEC);
        toClient(registrar, PlayerMessagesCP.TYPE, PlayerMessagesCP.STREAM_CODEC);
        toClient(registrar, SkillOverlayCP.TYPE, SkillOverlayCP.STREAM_CODEC);
        toClient(registrar, NoticeOverlayCP.TYPE, NoticeOverlayCP.STREAM_CODEC);
        toClient(registrar, TitleOverlayCP.TYPE, TitleOverlayCP.STREAM_CODEC);
        toClient(registrar, PerkGroupsSyncCP.TYPE, PerkGroupsSyncCP.STREAM_CODEC);
        toClient(registrar, PowerOverridesSyncCP.TYPE, PowerOverridesSyncCP.STREAM_CODEC);
        toClient(registrar, PowerProcCP.TYPE, PowerProcCP.STREAM_CODEC);
        toClient(registrar, IntegrationStatusCP.TYPE, IntegrationStatusCP.STREAM_CODEC);
        toClient(registrar, GuardStateCP.TYPE, GuardStateCP.STREAM_CODEC);
        toClient(registrar, TideJournalCP.TYPE, TideJournalCP.STREAM_CODEC);
        toClient(registrar, SkillVisualsSyncCP.TYPE, SkillVisualsSyncCP.STREAM_CODEC);
        // Per-entity presentation: the perk state of a player somebody else's client is drawing.
        toClient(registrar, TitansGripSyncCP.TYPE, TitansGripSyncCP.STREAM_CODEC);
        toClient(registrar, FeatureAvailabilityCP.TYPE, FeatureAvailabilityCP.STREAM_CODEC);

        // Serverbound. Each carries an intent; the server validates and decides.
        registrar.playToServer(InspectStackSP.TYPE, InspectStackSP.STREAM_CODEC, InspectStackSP::handle);
        registrar.playToServer(SkillLevelUpSP.TYPE, SkillLevelUpSP.STREAM_CODEC, SkillLevelUpSP::handle);
        // One signed adjustment for a whole bulk click: the rate limiter admits one packet of a type
        // every two ticks, so N single-level packets lost N-1 of them (RS10-007).
        registrar.playToServer(AdjustPassiveSP.TYPE, AdjustPassiveSP.STREAM_CODEC, AdjustPassiveSP::handle);
        registrar.playToServer(TogglePerkSP.TYPE, TogglePerkSP.STREAM_CODEC, TogglePerkSP::handle);
        registrar.playToServer(SetPlayerTitleSP.TYPE, SetPlayerTitleSP.STREAM_CODEC, SetPlayerTitleSP::handle);
        registrar.playToServer(OpenEnderChestSP.TYPE, OpenEnderChestSP.STREAM_CODEC, OpenEnderChestSP::handle);
        registrar.playToServer(PowerEquipSP.TYPE, PowerEquipSP.STREAM_CODEC, PowerEquipSP::handle);
        registrar.playToServer(TideJournalSP.TYPE, TideJournalSP.STREAM_CODEC, TideJournalSP::handle);
    }

    private static <T extends CustomPacketPayload> void toClient(PayloadRegistrar registrar,
                                                                CustomPacketPayload.Type<T> type,
                                                                StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        registrar.playToClient(type, codec, ClientboundDispatch::route);
    }

    /** The sending player of a serverbound payload, or {@code null} if the context has none. */
    @Nullable
    public static ServerPlayer sender(IPayloadContext context) {
        return context.player() instanceof ServerPlayer player ? player : null;
    }

    public static void sendToServer(CustomPacketPayload message) {
        PacketDistributor.sendToServer(message);
    }

    public static void sendToPlayer(CustomPacketPayload message, ServerPlayer serverPlayer) {
        PacketDistributor.sendToPlayer(serverPlayer, message);
    }

    public static void sendToAllClients(CustomPacketPayload message) {
        if (RunicSkills.server == null) return;
        PacketDistributor.sendToAllPlayers(message);
    }

    /** Sends to every player tracking {@code entity}, and to the entity itself if it is a player. */
    public static void sendToTrackingAndSelf(CustomPacketPayload message, Entity entity) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, message);
    }

    /**
     * Sends to every client near a point in one dimension.
     *
     * <p>Added for Power proc presentation, which is the first thing this mod sends to anyone but the
     * acting player: a proc is something bystanders should see, and a radius keeps that from becoming
     * a server-wide broadcast.
     */
    public static void sendNear(CustomPacketPayload message, Vec3 origin, double radius,
                                ResourceKey<Level> dimension) {
        if (RunicSkills.server == null) return;
        ServerLevel level = RunicSkills.server.getLevel(dimension);
        if (level == null) return;
        PacketDistributor.sendToPlayersNear(level, null, origin.x, origin.y, origin.z, radius, message);
    }
}
