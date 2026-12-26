package com.otectus.runicskills.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkChannel;
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.network.registration.PayloadRegistration;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A test server player that can actually be sent packets.
 *
 * <p>Forge's {@code GameTestHelper.makeMockServerPlayerInLevel} cannot supply one. It hands
 * {@code PlayerList.placeNewPlayer} a {@link Connection} that was never bound to a netty channel,
 * and the login path it runs calls {@code NetworkFilters.injectIfNecessary}, which dereferences
 * {@code connection.channel().pipeline()}. The mock player therefore faults while it is being
 * built, before the test under it has asserted anything — a harness defect, not a product one.
 *
 * <p>Most tests in this source set sidestep the whole question by building a bare
 * {@code new ServerPlayer(...)} and staying off every packet-sending path: see
 * {@code DurabilityPerksGameTest}, which silences the container synchronizer, and
 * {@code EfficientCraftingGameTest}, which drives a slot directly rather than through a menu. That
 * is not available when the product call under test is itself a send —
 * {@code Inventory.placeItemBackInInventory} and {@code ServerPlayer.awardRecipes} both write to
 * {@code player.connection}, and muting them would change what the test proves.
 *
 * <p>So the player gets a real {@link ServerGamePacketListenerImpl} over a connection that is live
 * on an {@link EmbeddedChannel}: every packet is genuinely constructed and written, and ends up in
 * the channel's in-memory outbound queue instead of on a socket.
 */
public final class MockPlayers {

    /**
     * The channel each player built here writes to, so a test can read what was actually sent.
     *
     * <p>{@code Connection} keeps its channel private and offers no getter, and the two factories
     * below are the only places the {@link EmbeddedChannel} exists. Recording it here is what lets a
     * test about a send assert on the send itself rather than on a proxy for it — see
     * {@code TitansGripGameTest}, where the product call under test is a
     * {@code PacketDistributor} dispatch and the queue is the only place its result is visible on a
     * server with no real client attached.
     *
     * <p>Keyed by profile UUID, not by the player: {@code Entity.equals} compares network ids, and
     * a server recycles those, so a map keyed by the entity could hand a test the channel of a
     * player that logged out earlier in the batch. {@link #logOut} drops the entry, which is also
     * what keeps a batch's worth of queued login packets from accumulating.
     */
    private static final Map<UUID, EmbeddedChannel> CHANNELS = new HashMap<>();

    private MockPlayers() {}

    /**
     * The in-memory outbound queue of a player built by this class, or {@code null} for any other
     * player.
     *
     * <p>Every packet the server writes to that player lands in
     * {@link EmbeddedChannel#outboundMessages()} unencoded, in order. A test that wants to observe
     * one send should clear the queue immediately before the call, because a logged-in player has
     * already been sent a great deal.
     */
    public static EmbeddedChannel channelOf(ServerPlayer player) {
        return player == null ? null : CHANNELS.get(player.getUUID());
    }

    /**
     * A server player in the test level, holding a working in-memory packet sink.
     *
     * <p>{@code name} only has to be unique per test, exactly as for the hand-built players
     * elsewhere in this package; the player is never added to the server's player list.
     */
    public static ServerPlayer connectedServerPlayer(GameTestHelper helper, String name) {
        return connectedServerPlayer(helper.getLevel(), name);
    }

    /** {@link #connectedServerPlayer(GameTestHelper, String)} for callers outside a GameTest (production validation). */
    public static ServerPlayer connectedServerPlayer(ServerLevel level, String name) {
        GameProfile profile = new GameProfile(
                UUID.nameUUIDFromBytes(("runicskills-gametest:" + name).getBytes()), profileName(name));
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        attachConnection(player);
        return withoutRandomCrits(player);
    }

    /**
     * Gives an already-constructed server player (an anonymous subclass a test needs, say) the same
     * in-memory, negotiated connection {@link #connectedServerPlayer} builds.
     */
    public static void attachConnection(ServerPlayer player) {
        attachConnection(player, new Connection(PacketFlow.SERVERBOUND));
    }

    /** {@link #attachConnection(ServerPlayer)} over a caller-supplied connection (a recording subclass). */
    public static void attachConnection(ServerPlayer player, Connection connection) {
        // Registering the connection as the channel's only handler fires channelActive, and that is
        // what assigns Connection.channel the send path reads back.
        CHANNELS.put(player.getUUID(), new EmbeddedChannel(connection));
        negotiateAsModdedClient(connection);
        // The listener's constructor assigns itself to player.connection.
        new ServerGamePacketListenerImpl(player.server, connection, player,
                moddedCookie(CommonListenerCookie.createInitial(player.getGameProfile(), false)));
    }

    /**
     * A server player that is genuinely logged in: in the player list, in the level, and ticked.
     *
     * <p>{@link #connectedServerPlayer} is enough for anything that only needs packets to have
     * somewhere to go, and it deliberately stops short of the login path. Some product code cannot
     * be tested without going further -- anything that resolves a player <em>from</em> the player
     * list, or that depends on the player having been ticked (a raised shield takes five ticks to
     * become a block). Those need a real login, and the reason the harness could not do one is
     * fixed here rather than worked around: {@code placeNewPlayer} faults on a connection with no
     * netty channel, and this one has an {@link EmbeddedChannel}, so the login runs and every
     * packet it sends lands in an in-memory queue.
     *
     * <p>Callers must {@link #logOut} at the end of the test. A player left in the list is ticked
     * for the rest of the run and would leak into every test after it.
     */
    public static ServerPlayer onlineServerPlayer(GameTestHelper helper, String name) {
        ServerLevel level = helper.getLevel();
        GameProfile profile = new GameProfile(
                UUID.nameUUIDFromBytes(("runicskills-gametest:" + name).getBytes()), profileName(name));
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());

        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        CHANNELS.put(profile.getId(), new EmbeddedChannel(connection));
        negotiateAsModdedClient(connection);
        try {
            level.getServer().getPlayerList().placeNewPlayer(connection, player, moddedCookie(cookie));
        } catch (RuntimeException failure) {
            // Another mod's login handling threw; say where, since the reporter logs only the message.
            throw GameTestHolders.describe(failure);
        }
        return withoutRandomCrits(player);
    }

    /**
     * Gives {@code connection} the payload setup a NeoForge client running this exact mod set ends the
     * configuration phase with: every registered payload, at its registered version.
     *
     * <p>NeoForge refuses to send a payload on a connection that did not negotiate its channel
     * ({@code NetworkRegistry.checkPacket}: "Payload ... may not be sent to the client!"). A real
     * client negotiates during configuration, which these hand-built connections skip, so without
     * this every send to a test player would throw. Negotiating the whole registry, rather than just
     * Runic's own payloads, is what keeps another mod's clone or login packet from failing a test
     * that has no opinion about it. The registry is read reflectively because NeoForge keeps it
     * private; this is test scaffolding only.
     */
    @SuppressWarnings("unchecked")
    static void negotiateAsModdedClient(Connection connection) {
        Map<ConnectionProtocol, Map<ResourceLocation, PayloadRegistration<?>>> registrations;
        try {
            java.lang.reflect.Field field = NetworkRegistry.class.getDeclaredField("PAYLOAD_REGISTRATIONS");
            field.setAccessible(true);
            registrations = (Map<ConnectionProtocol, Map<ResourceLocation, PayloadRegistration<?>>>) field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("NeoForge's payload registry moved; update MockPlayers", e);
        }
        Map<ConnectionProtocol, Map<ResourceLocation, NetworkChannel>> channels = new LinkedHashMap<>();
        registrations.forEach((protocol, byId) -> {
            Map<ResourceLocation, NetworkChannel> negotiated = new LinkedHashMap<>();
            byId.forEach((id, registration) -> negotiated.put(id, new NetworkChannel(id, registration.version())));
            channels.put(protocol, negotiated);
        });
        ChannelAttributes.setPayloadSetup(connection, new NetworkPayloadSetup(channels));
        ChannelAttributes.setConnectionType(connection, ConnectionType.NEOFORGE);
    }

    private static CommonListenerCookie moddedCookie(CommonListenerCookie cookie) {
        return new CommonListenerCookie(cookie.gameProfile(), cookie.latency(), cookie.clientInformation(),
                cookie.transferred(), ConnectionType.NEOFORGE);
    }

    /**
     * A player name a real client could have: at most 16 characters. Fixture names are descriptive
     * and often longer, and some mods write the profile name into a packet with vanilla's 16-character
     * bound (FTB Teams does, on login). A longer fixture name keeps its first eleven characters and gains
     * a short hash, so it stays readable in logs and distinct within a batch; the UUID is still derived
     * from the full name.
     */
    public static String profileName(String name) {
        if (name.length() <= 16) return name;
        return name.substring(0, 11) + "_" + String.format("%04x", name.hashCode() & 0xffff);
    }

    /**
     * Apothic Attributes gives every attacker a 5% critical hit chance, rolled on the damage events
     * that tests post themselves, so a test of an exact amount would fail one run in twenty. A test
     * that wants crits sets the chance itself.
     */
    private static ServerPlayer withoutRandomCrits(ServerPlayer player) {
        var critChance = BuiltInRegistries.ATTRIBUTE.getHolder(
                ResourceLocation.fromNamespaceAndPath("apothic_attributes", "crit_chance")).orElse(null);
        if (critChance != null && player.getAttribute(critChance) != null) {
            player.getAttribute(critChance).setBaseValue(0);
        }
        return player;
    }

    /** Logs one out again, so the next test in the batch starts without it. */
    public static void logOut(ServerPlayer player) {
        if (player != null && player.getServer() != null) {
            player.getServer().getPlayerList().remove(player);
        }
        if (player != null) CHANNELS.remove(player.getUUID());
    }
}
