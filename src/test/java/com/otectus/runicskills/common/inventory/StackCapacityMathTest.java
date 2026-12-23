package com.otectus.runicskills.common.inventory;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StackCapacityMathTest {
    /** Boundary counts named in the 2.4.9 specification plus Runic limit +/- 1. */
    private static final int[] BOUNDARIES = {
            1, 16, 63, 64, 65, 98, 99, 100, 127, 128, 129, 191, 192, 193, 255, 256, 257, 1_048_576, 1_048_577
    };

    private static StackRepresentationProvider.ArtifactMetadata artifact(
            String modId, String version, String sha256, String pkg, Set<String> mixins) {
        return new StackRepresentationProvider.ArtifactMetadata(
                modId, version, sha256, pkg, List.of(modId + ".mixins.json"), mixins, true);
    }

    @Test
    void randomizedTransfersConserveIncludingOverLimitDestinations() {
        Random random = new Random(220);
        for (int trial = 0; trial < 10000; trial++) {
            int source = random.nextInt(1025), target = random.nextInt(300), limit = 64 * (1 + random.nextInt(4));
            int moved = StackCapacityMath.insertable(source, target, limit);
            assertEquals(source + target, source - moved + target + moved);
            assertTrue(moved >= 0 && moved <= source);
            assertTrue(target >= limit ? moved == 0 : target + moved <= limit);
        }
        assertEquals(0, StackCapacityMath.insertable(256, 192, 64));
        assertEquals(1, StackCapacityMath.insertable(Integer.MAX_VALUE, 255, 256));
    }

    @Test
    void largeExternalCountsDoNotOverflowTheTransferArithmetic() {
        long huge = Integer.MAX_VALUE;
        assertEquals(0L, StackCapacityMath.insertable(huge, huge, huge));
        assertEquals(1L, StackCapacityMath.insertable(huge, huge - 1L, huge));
        assertEquals(huge - 64L, StackCapacityMath.insertable(huge, 64L, huge));
        for (int trial = 0; trial < 1000; trial++) {
            long source = Integer.MAX_VALUE - trial, destination = Integer.MAX_VALUE - 2L * trial;
            long moved = StackCapacityMath.insertable(source, destination, (long) Integer.MAX_VALUE);
            assertTrue(moved >= 0 && moved <= source, "moved " + moved);
            assertTrue(destination + moved <= Integer.MAX_VALUE);
            assertEquals(source + destination, (source - moved) + (destination + moved));
        }
    }

    @Test
    void specialItemsAndForeignCapacitiesRemainNative() {
        assertEquals(128, StackCapacityMath.capacity(64, true, 1));
        assertEquals(192, StackCapacityMath.capacity(64, true, 2));
        assertEquals(256, StackCapacityMath.capacity(64, true, 3));
        for (int natural : new int[]{1, 16, 99, 512}) {
            assertEquals(natural, StackCapacityMath.capacity(natural, true, 3));
        }
        assertEquals(64, StackCapacityMath.capacity(64, false, 3));
    }

    @Test
    void packMuleGrantIsBoundedByTheRanksThatExist() {
        assertEquals(256, StackCapacityMath.capacity(64, true, 99));
        assertEquals(64, StackCapacityMath.capacity(64, true, 0));
        assertEquals(64, StackCapacityMath.capacity(64, true, -5));
        assertEquals(1_000_000, StackCapacityMath.capacity(1_000_000, true, 3));
    }

    @Test
    void runicRepresentationBoundIsUnchanged() {
        assertEquals(1_048_576, StackCapacityMath.MAX_SERIALIZED_COUNT);
        assertEquals(1_048_576, StackRepresentationProvider.RUNIC.maxRepresentableCount());
        for (int count : BOUNDARIES) {
            boolean legal = count <= StackCapacityMath.MAX_SERIALIZED_COUNT;
            assertEquals(legal, StackCapacityMath.representable(count, StackRepresentationProvider.RUNIC),
                    "RUNIC representable " + count);
            if (legal) assertEquals(count, StackCapacityMath.checkedCount(count, StackRepresentationProvider.RUNIC));
            else assertThrows(IllegalArgumentException.class,
                    () -> StackCapacityMath.checkedCount(count, StackRepresentationProvider.RUNIC));
        }
        assertTrue(StackRepresentationProvider.RUNIC.ownsNbtCount());
        assertTrue(StackRepresentationProvider.RUNIC.ownsNetworkCount());
        assertTrue(StackRepresentationProvider.RUNIC.grantsPackMuleCapacity());
    }

    @Test
    void foreignProvidersAreNotJudgedByTheRunicLimit() {
        for (StackRepresentationProvider provider : new StackRepresentationProvider[]{
                StackRepresentationProvider.EXTERNAL_DELEGATED, StackRepresentationProvider.UNSUPPORTED_OVERLAP}) {
            assertEquals(Integer.MAX_VALUE, provider.maxRepresentableCount(), provider + " bound");
            for (int count : BOUNDARIES) {
                assertTrue(StackCapacityMath.representable(count, provider), provider + " rejected " + count);
                assertEquals(count, StackCapacityMath.checkedCount(count, provider));
            }
            assertEquals(Integer.MAX_VALUE, StackCapacityMath.checkedCount(Integer.MAX_VALUE, provider));
            assertFalse(provider.ownsNbtCount(), provider + " must install no NBT codec");
            assertFalse(provider.ownsNetworkCount(), provider + " must install no packet codec");
            assertFalse(provider.grantsPackMuleCapacity(), provider + " must defer Pack Mule");
        }
    }

    @Test
    void nonPositiveCountsAreInvalidEverywhere() {
        for (StackRepresentationProvider provider : StackRepresentationProvider.values()) {
            for (int count : new int[]{0, -1, Integer.MIN_VALUE}) {
                assertFalse(StackCapacityMath.representable(count, provider), provider + " accepted " + count);
                assertThrows(IllegalArgumentException.class,
                        () -> StackCapacityMath.checkedCount(count, provider));
            }
        }
    }

    @Test
    void nullOrThrowingLoadingModListFailsClosedRatherThanGuessingRunic() {
        var nullList = StackRepresentationProvider.resolveFromSupplier(() -> null);
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, nullList.provider());
        assertTrue(nullList.resolutionFailed());
        assertFalse(nullList.safeDecodePath());
        assertFalse(nullList.boundKnown());
        assertFalse(nullList.ownsSaveCountWrites());
        assertFalse(nullList.ownsOrdinaryPacketCounts());
        assertFalse(nullList.grantsPackMuleCapacity());

        var throwing = StackRepresentationProvider.resolveFromSupplier(() -> {
            throw new IllegalStateException("simulated FML failure");
        });
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, throwing.provider());
        assertTrue(throwing.resolutionFailed());
        assertFalse(throwing.safeDecodePath());
        assertFalse(throwing.grantsPackMuleCapacity());

        // Outside FML in unit tests, LoadingModList.get() is null -> fail-closed UNSUPPORTED_OVERLAP.
        var direct = StackRepresentationProvider.decision();
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, direct.provider());
        assertTrue(direct.resolutionFailed());
        assertFalse(direct.safeDecodePath());
    }

    @Test
    void forgeSupportedProfilesUnknownVersionsMissingHashesAndConflicts() {
        // Standalone & unrelated mods -> RUNIC
        var empty = StackRepresentationProvider.evaluateArtifacts(List.of());
        assertEquals(StackRepresentationProvider.RUNIC, empty.provider());
        assertTrue(empty.ownsSaveCountWrites() && empty.ownsOrdinaryPacketCounts() && empty.grantsPackMuleCapacity());
        assertTrue(empty.boundKnown() && empty.safeDecodePath() && !empty.resolutionFailed());

        var unrelated = StackRepresentationProvider.evaluateArtifacts(List.of(
                artifact("jei", "15.2.0", "aaaa", "mezz.jei.mixin", Set.of("mezz.jei.mixin.ScreenMixin"))));
        assertEquals(StackRepresentationProvider.RUNIC, unrelated.provider());

        // Forge Numismatic Overhaul Reforged Again 2.0.0, 2.0.1, 2.0.2
        for (String[] row : new String[][]{
                {"2.0.0", StackRepresentationProvider.INSPECTED_NUMISMATIC_2_0_0_SHA256, "com.nyfaria.numismaticoverhaul.mixin"},
                {"2.0.1", StackRepresentationProvider.INSPECTED_NUMISMATIC_2_0_1_SHA256, "tallestred.numismaticoverhaul.mixin"},
                {"2.0.2", StackRepresentationProvider.INSPECTED_NUMISMATIC_2_0_2_SHA256, "tallestred.numismaticoverhaul.mixin"},
                {"2.0.2", "unavailable", "tallestred.numismaticoverhaul.mixin"} // missing/remapped hash isolated from owner detection
        }) {
            var noMod = artifact("numismaticoverhaul", row[0], row[1], row[2], Set.of(
                    row[2] + ".ninetynine.ItemStackMixin",
                    row[2] + ".ninetynine.FriendlyByteBufMixin",
                    row[2] + ".ninetynine.ServerGamePacketListenerImplMixin",
                    row[2] + ".InvWrapperMixin"));
            var d = StackRepresentationProvider.evaluateArtifacts(List.of(noMod));
            assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED, d.provider(), "Numismatic " + row[0]);
            assertFalse(d.ownsSaveCountWrites());
            assertFalse(d.ownsOrdinaryPacketCounts());
            assertFalse(d.ownsCreativePlacement());
            assertFalse(d.grantsPackMuleCapacity());
            assertTrue(d.safeDecodePath() && d.boundKnown());
            assertEquals("numismaticoverhaul", d.primaryOwnerModId());
            assertEquals("Numismatic Overhaul", d.primaryOwnerLabel());
            assertTrue(d.wireSignature().startsWith("ext:numismaticoverhaul:"));
        }

        // Unknown Numismatic build with global hooks -> UNSUPPORTED_OVERLAP, boundKnown=false
        var unknownNo = artifact("numismaticoverhaul", "2.9.0", "deadbeef", "tallestred.numismaticoverhaul.mixin",
                Set.of("tallestred.numismaticoverhaul.mixin.ninetynine.ItemStackMixin"));
        var dUnknownNo = StackRepresentationProvider.evaluateArtifacts(List.of(unknownNo));
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, dUnknownNo.provider());
        assertFalse(dUnknownNo.boundKnown());
        assertFalse(dUnknownNo.grantsPackMuleCapacity());
        assertTrue(dUnknownNo.safeDecodePath());

        // Forge All Stacks Infinite 14.3.0.11
        var asi = artifact("allstacksinfinite", "14.3.0.11",
                StackRepresentationProvider.INSPECTED_ALL_STACKS_INFINITE_SHA256,
                "net.rexbeto.allstacksinfinite.mixin",
                Set.of("net.rexbeto.allstacksinfinite.mixin.ItemStackMixin",
                        "net.rexbeto.allstacksinfinite.mixin.ServerGamePacketListenerImplMixin"));
        var dAsi = StackRepresentationProvider.evaluateArtifacts(List.of(asi));
        assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED, dAsi.provider());
        assertFalse(dAsi.ownsSaveCountWrites());
        assertFalse(dAsi.ownsOrdinaryPacketCounts());
        assertFalse(dAsi.grantsPackMuleCapacity());
        assertTrue(dAsi.owners().ordinaryPacketCounts().contains("InventoryPacketStackCodec"));
        assertNotEquals(
                StackRepresentationProvider.evaluateArtifacts(List.of(
                        artifact("numismaticoverhaul", "2.0.2",
                                StackRepresentationProvider.INSPECTED_NUMISMATIC_2_0_2_SHA256,
                                "tallestred.numismaticoverhaul.mixin",
                                Set.of("tallestred.numismaticoverhaul.mixin.ninetynine.ItemStackMixin")))).wireSignature(),
                dAsi.wireSignature());

        // Pairwise and 3-provider conflicts: deterministic across all shuffled orders
        var bigger = artifact("biggerstacks", StackRepresentationProvider.VERIFIED_BIGGER_STACKS,
                StackRepresentationProvider.INSPECTED_BIGGER_STACKS_SHA256,
                "portb.biggerstacks.mixin", Set.of("portb.biggerstacks.mixin.ItemStackMixin"));
        var mega = artifact("megastacks", StackRepresentationProvider.VERIFIED_MEGA_STACKS,
                StackRepresentationProvider.INSPECTED_MEGA_STACKS_SHA256,
                "com.megastacks.mixin", Set.of("com.megastacks.mixin.ItemStackMixin"));
        var numis202 = artifact("numismaticoverhaul", "2.0.2",
                StackRepresentationProvider.INSPECTED_NUMISMATIC_2_0_2_SHA256,
                "tallestred.numismaticoverhaul.mixin",
                Set.of("tallestred.numismaticoverhaul.mixin.ninetynine.ItemStackMixin"));

        var pairNumisBigger = StackRepresentationProvider.evaluateArtifacts(List.of(numis202, bigger));
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, pairNumisBigger.provider());
        assertFalse(pairNumisBigger.grantsPackMuleCapacity());
        assertFalse(pairNumisBigger.boundKnown());
        assertEquals(2, pairNumisBigger.participants().size());
        assertTrue(pairNumisBigger.detail().contains("ConfigPlugin"));

        List<StackRepresentationProvider.ArtifactMetadata> triple = new ArrayList<>(List.of(bigger, mega, numis202, asi));
        var baselineTriple = StackRepresentationProvider.evaluateArtifacts(triple);
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, baselineTriple.provider());
        assertEquals(4, baselineTriple.participants().size());
        Random rng = new Random(42);
        for (int i = 0; i < 20; i++) {
            Collections.shuffle(triple, rng);
            var shuffled = StackRepresentationProvider.evaluateArtifacts(triple);
            assertEquals(baselineTriple.provider(), shuffled.provider());
            assertEquals(baselineTriple.wireSignature(), shuffled.wireSignature());
            assertEquals(baselineTriple.participants(), shuffled.participants());
            assertEquals(baselineTriple.detail(), shuffled.detail());
        }
    }

    @Test
    void providerSelectionHandlesLegacyTwoArgEvaluator() {
        var absent = StackRepresentationProvider.evaluate(null, null);
        assertEquals(StackRepresentationProvider.RUNIC, absent.provider());

        var megaExact = StackRepresentationProvider.evaluate(null,
                new StackRepresentationProvider.DetectedMod(
                        StackRepresentationProvider.MEGA_STACKS,
                        StackRepresentationProvider.VERIFIED_MEGA_STACKS,
                        StackRepresentationProvider.INSPECTED_MEGA_STACKS_SHA256));
        assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED, megaExact.provider());
        assertTrue(megaExact.detail().contains("Mega Stacks 1.0.0"));

        var megaRemapped = StackRepresentationProvider.evaluate(null,
                new StackRepresentationProvider.DetectedMod(
                        StackRepresentationProvider.MEGA_STACKS,
                        StackRepresentationProvider.VERIFIED_MEGA_STACKS,
                        "deadbeef"));
        assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED, megaRemapped.provider());
        assertTrue(megaRemapped.detail().contains("Sinytra Connector"));

        var megaUnverified = StackRepresentationProvider.evaluate(null,
                new StackRepresentationProvider.DetectedMod(
                        StackRepresentationProvider.MEGA_STACKS, "2.0.0", "abcd"));
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, megaUnverified.provider());

        var biggerExact = StackRepresentationProvider.evaluate(
                new StackRepresentationProvider.DetectedMod(
                        StackRepresentationProvider.BIGGER_STACKS,
                        StackRepresentationProvider.VERIFIED_BIGGER_STACKS,
                        StackRepresentationProvider.INSPECTED_BIGGER_STACKS_SHA256),
                null);
        assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED, biggerExact.provider());

        var biggerUnverified = StackRepresentationProvider.evaluate(
                new StackRepresentationProvider.DetectedMod(
                        StackRepresentationProvider.BIGGER_STACKS, "1.0.3", "1234"),
                null);
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, biggerUnverified.provider());

        var both = StackRepresentationProvider.evaluate(
                new StackRepresentationProvider.DetectedMod(
                        StackRepresentationProvider.BIGGER_STACKS,
                        StackRepresentationProvider.VERIFIED_BIGGER_STACKS, "1111"),
                new StackRepresentationProvider.DetectedMod(
                        StackRepresentationProvider.MEGA_STACKS,
                        StackRepresentationProvider.VERIFIED_MEGA_STACKS, "2222"));
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, both.provider());
        assertTrue(both.detail().contains("Bigger Stacks") && both.detail().contains("Mega Stacks"));
    }
}
