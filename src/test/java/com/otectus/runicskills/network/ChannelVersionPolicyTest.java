package com.otectus.runicskills.network;

import net.minecraftforge.network.NetworkRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.Logger;
import org.slf4j.helpers.MessageFormatter;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Probes are silent, real mismatches are not, and neither is ever accepted. */
class ChannelVersionPolicyTest {

    private static final String LOCAL = "runic:forge1201:v1";

    private final List<String> logged = new ArrayList<>();
    private final ChannelVersionPolicy policy =
            new ChannelVersionPolicy("runicskills:stack_wire", LOCAL, "Match the mods.", recordingLogger());

    @Test
    void theSameVersionIsAcceptedSilentlyInBothDirections() {
        assertTrue(policy.acceptsClient(LOCAL));
        assertTrue(policy.acceptsServer(LOCAL));
        assertEquals(List.of(), logged);
    }

    @Test
    void loaderSentinelsAreRefusedSilentlyHoweverOftenTheyAreAsked() {
        for (String sentinel : List.of(NetworkRegistry.ABSENT.version(), NetworkRegistry.ACCEPTVANILLA,
                "ABSENT", "ABSENT ?", "ABSENT \uFFFD\uFFFD", "ALLOWVANILLA", "ALLOWVANILLA ???")) {
            for (int probe = 0; probe < 100; probe++) {
                assertFalse(policy.acceptsClient(sentinel), sentinel);
                assertFalse(policy.acceptsServer(sentinel), sentinel);
            }
        }
        assertEquals(List.of(), logged);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "runic:forge1201:v2", "RUNIC:FORGE1201:V1", "runic:forge1201:v1 ",
            "absent", "ABSENTEE", "ALLOWVANILLAX", "biggerstacks:v1"})
    void anythingElseIsRefusedAndReported(String peer) {
        assertFalse(policy.acceptsClient(peer));
        assertFalse(policy.acceptsServer(peer));
        assertEquals(2, logged.size(), logged.toString());
    }

    @Test
    void aMismatchNamesTheChannelBothVersionsAndTheRemedy() {
        policy.acceptsClient("other:v9");
        String line = logged.get(0);
        for (String part : List.of("WARN", "runicskills:stack_wire", LOCAL, "client", "other:v9", "Match the mods.")) {
            assertTrue(line.contains(part), line);
        }
    }

    /** A login is an event; every refused one is worth a line. */
    @Test
    void everyRefusedLoginIsReported() {
        for (int login = 0; login < 3; login++) policy.acceptsClient("other:v9");
        assertEquals(3, logged.size());
    }

    /** Refreshing the server list asks again about the same servers. */
    @Test
    void repeatedServerListPingsReportEachVersionOnce() {
        for (int refresh = 0; refresh < 50; refresh++) {
            policy.acceptsServer("other:v8");
            policy.acceptsServer(LOCAL);
            policy.acceptsServer("other:v9");
        }
        assertEquals(2, logged.size(), logged.toString());
    }

    @Test
    void aHostileVersionCannotForgeOrFloodLogLines() {
        assertFalse(policy.acceptsClient("x\n[Server thread/INFO] fake\r\u2028" + "y".repeat(10_000)));
        String line = logged.get(0);
        assertTrue(line.length() < 400, "unbounded: " + line.length());
        assertTrue(line.chars().noneMatch(c -> Character.isISOControl(c) || c == '\u2028'), line);
    }

    private Logger recordingLogger() {
        return (Logger) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Logger.class},
                (proxy, method, args) -> {
                    if (args == null || !(args[0] instanceof String format)) {
                        return method.getReturnType() == boolean.class ? true : null;
                    }
                    Object[] values = args.length == 2 && args[1] instanceof Object[] array ? array : new Object[0];
                    logged.add(method.getName().toUpperCase() + " "
                            + MessageFormatter.arrayFormat(format, values).getMessage());
                    return null;
                });
    }
}
