package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import com.otectus.runicskills.network.ServerNetworking;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.ServerStatusPing;

/** Drives the registered channels through the loader's own compatibility probes. */
@GameTestHolder(RunicSkills.MOD_ID)
@PrefixGameTestTemplate(false)
public class ChannelNegotiationGameTest {

    private static final ResourceLocation NETWORK = new ResourceLocation(RunicSkills.MOD_ID, "network");
    private static final ResourceLocation STACK_WIRE = new ResourceLocation(RunicSkills.MOD_ID, "stack_wire");

    /** {@code new ServerStatusPing()} is what MinecraftServer builds every five seconds. */
    @GameTest(template = "empty")
    public static void statusRefreshesAreSilentAndStillAdvertiseRequiredChannels(GameTestHelper helper) {
        try (LogCapture log = new LogCapture()) {
            for (int refresh = 0; refresh < 3; refresh++) {
                var channels = new ServerStatusPing().channels();
                assertRequired(helper, channels.get(NETWORK), ServerNetworking.protocolVersion());
                assertRequired(helper, channels.get(STACK_WIRE), StackRepresentationProvider.wireProtocolSignature());
            }
            helper.assertTrue(log.containing("").isEmpty(), "Status refresh logged: " + log.containing(""));
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void vanillaPeersAreRefusedOnBothChannelsWithoutOurOwnLogging(GameTestHelper helper) {
        try (LogCapture log = new LogCapture()) {
            for (var rejected : java.util.List.of(NetworkRegistry.getServerNonVanillaNetworkMods(),
                    NetworkRegistry.getClientNonVanillaNetworkMods())) {
                helper.assertTrue(rejected.contains(NETWORK.toString()) && rejected.contains(STACK_WIRE.toString()),
                        "A required channel accepted a vanilla peer; rejected only " + rejected);
            }
            helper.assertTrue(log.containing("").isEmpty(), "Vanilla probe logged: " + log.containing(""));
        }
        helper.succeed();
    }

    /** What the multiplayer screen runs on the client for each server it pings, on every refresh. */
    @GameTest(template = "empty")
    public static void serverListRefreshesReportAMismatchedServerOnce(GameTestHelper helper) {
        var matching = new ServerStatusPing().channels();
        var mismatched = new java.util.HashMap<>(matching);
        String version = "other:" + Long.toHexString(System.nanoTime());
        mismatched.put(STACK_WIRE, new ServerStatusPing.ChannelData(STACK_WIRE, version, false));
        var absent = new java.util.HashMap<>(matching);
        absent.remove(NETWORK);
        absent.remove(STACK_WIRE);
        try (LogCapture log = new LogCapture()) {
            for (int refresh = 0; refresh < 5; refresh++) {
                helper.assertTrue(NetworkRegistry.checkListPingCompatibilityForClient(matching), "Matching server refused");
                helper.assertTrue(!NetworkRegistry.checkListPingCompatibilityForClient(mismatched), "Mismatch accepted");
                helper.assertTrue(!NetworkRegistry.checkListPingCompatibilityForClient(absent), "Vanilla server accepted");
            }
            helper.assertTrue(log.containing("").size() == 1 && log.containing(version).size() == 1,
                    "Expected one mismatch report, got " + log.containing(""));
        }
        helper.succeed();
    }

    /** Forge's {@code required} component holds "accepts a peer without this channel". */
    private static void assertRequired(GameTestHelper helper, ServerStatusPing.ChannelData data, String version) {
        helper.assertTrue(data != null && data.version().equals(version) && !data.required(),
                "Expected a required channel at " + version + ", got " + data);
    }
}
