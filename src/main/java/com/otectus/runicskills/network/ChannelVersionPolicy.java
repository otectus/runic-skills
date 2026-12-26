package com.otectus.runicskills.network;

import com.otectus.runicskills.common.util.LogOnce;
import net.minecraftforge.network.NetworkRegistry;
import org.slf4j.Logger;

/**
 * Exact-match version acceptance for one required {@code SimpleChannel}.
 *
 * <p>Forge does not only call these predicates when somebody connects. {@code MinecraftServer} rebuilds
 * its status every five seconds, and each {@code ServerStatusPing} tests every channel's server-side
 * predicate with {@link NetworkRegistry#ABSENT} to advertise whether the channel is required. Vanilla
 * compatibility checks do the same with {@link NetworkRegistry#ACCEPTVANILLA}. Those are questions, not
 * peers: they are answered {@code false} and never logged. Forge itself logs and reports the refusal
 * when a real connection turns out to lack a required channel.
 *
 * <p>A real, different version is a genuine incompatibility and is reported. The two directions differ:
 * <ul>
 *   <li>{@link #acceptsClient} sees a real version only during a login, so every refusal is logged.</li>
 *   <li>{@link #acceptsServer} also runs for each server-list ping, so refreshing the multiplayer screen
 *       repeats it. Each distinct version is logged once per session.</li>
 * </ul>
 */
final class ChannelVersionPolicy {

    enum Verdict { MATCH, NOT_PRESENT, MISMATCH }

    /** Peer versions are remote input; Forge's own handshake bound is 256 characters. */
    private static final int MAX_LOGGED_VERSION = 64;

    private final String channel;
    private final String localVersion;
    private final String remedy;
    private final Logger logger;
    private final LogOnce serverMismatches;

    /** @param remedy one sentence telling the operator or player what to do about a mismatch */
    ChannelVersionPolicy(String channel, String localVersion, String remedy, Logger logger) {
        this.channel = channel;
        this.localVersion = localVersion;
        this.remedy = remedy;
        this.logger = logger;
        this.serverMismatches = LogOnce.with(logger);
    }

    String localVersion() {
        return localVersion;
    }

    /** Server-side predicate: does this server accept a client reporting {@code clientVersion}? */
    boolean acceptsClient(String clientVersion) {
        Verdict verdict = classify(localVersion, clientVersion);
        if (verdict == Verdict.MISMATCH) {
            logger.warn(MISMATCH_MESSAGE, channel, localVersion, "client", printable(clientVersion), remedy);
        }
        return verdict == Verdict.MATCH;
    }

    /** Client-side predicate: does this client accept a server reporting {@code serverVersion}? */
    boolean acceptsServer(String serverVersion) {
        Verdict verdict = classify(localVersion, serverVersion);
        if (verdict == Verdict.MISMATCH) {
            String shown = printable(serverVersion);
            serverMismatches.warn(shown, MISMATCH_MESSAGE, channel, localVersion, "server", shown, remedy);
        }
        return verdict == Verdict.MATCH;
    }

    private static final String MISMATCH_MESSAGE =
            "Runic Skills network protocol mismatch on {}: this side requires '{}', the {} reports '{}'. {}";

    static Verdict classify(String localVersion, String peerVersion) {
        if (localVersion.equals(peerVersion)) return Verdict.MATCH;
        return isLoaderSentinel(peerVersion) ? Verdict.NOT_PRESENT : Verdict.MISMATCH;
    }

    /**
     * Whether {@code version} is one of Forge's placeholders rather than something a peer reported.
     * The constants carry emoji after the word, so besides the exact values the leading word alone is
     * accepted: a build with different decoration still reads as a sentinel, while a real version that
     * merely starts with the same letters does not.
     */
    static boolean isLoaderSentinel(String version) {
        if (version == null) return false;
        return version.equals(NetworkRegistry.ABSENT.version())
                || version.equals(NetworkRegistry.ACCEPTVANILLA)
                || hasLeadingWord(version, "ABSENT")
                || hasLeadingWord(version, "ALLOWVANILLA");
    }

    private static boolean hasLeadingWord(String version, String word) {
        return version.startsWith(word)
                && (version.length() == word.length() || Character.isWhitespace(version.charAt(word.length())));
    }

    /** Bounds a remote string and removes control characters, so it cannot forge or flood log lines. */
    private static String printable(String version) {
        if (version == null) return "<none>";
        String bounded = version.length() > MAX_LOGGED_VERSION
                ? version.substring(0, MAX_LOGGED_VERSION) + "..." : version;
        return bounded.replaceAll("[\\p{Cntrl}\\u2028\\u2029]", "?");
    }
}
