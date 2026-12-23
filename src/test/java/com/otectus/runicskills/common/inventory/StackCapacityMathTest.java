package com.otectus.runicskills.common.inventory;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StackCapacityMathTest {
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
            assertFalse(provider.ownsNbtCount());
            assertFalse(provider.ownsNetworkCount());
            assertFalse(provider.grantsPackMuleCapacity());
        }
    }

    @Test
    void nonPositiveCountsAreInvalidEverywhere() {
        for (StackRepresentationProvider provider : StackRepresentationProvider.values()) {
            for (int count : new int[]{0, -1, Integer.MIN_VALUE}) {
                assertFalse(StackCapacityMath.representable(count, provider));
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
        assertFalse(nullList.ownsCreativeDecode());
        assertFalse(nullList.ownsCreativePlacement());
        assertFalse(nullList.grantsPackMuleCapacity());

        var throwing = StackRepresentationProvider.resolveFromSupplier(() -> {
            throw new IllegalStateException("simulated NeoForge FML failure");
        });
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, throwing.provider());
        assertTrue(throwing.resolutionFailed());
        assertFalse(throwing.safeDecodePath());

        // NeoForge's ModDevGradle test runner initializes a real LoadingModList containing only
        // minecraft/neoforge/runicskills, so the live default entry point resolves cleanly to RUNIC.
        var direct = StackRepresentationProvider.decision();
        assertEquals(StackRepresentationProvider.RUNIC, direct.provider());
        assertFalse(direct.resolutionFailed());
        assertTrue(direct.safeDecodePath());
    }

    @Test
    void neoforgeCoexistenceDelegationMisleadingMetadataAndConflicts() {
        // 1. NeoForge Numismatic Overhaul Reforged Again 2.0.0 & 2.0.1 -> RUNIC (coexists cleanly!)
        for (String[] row : new String[][]{
                {"2.0.0", StackRepresentationProvider.INSPECTED_NUMISMATIC_2_0_0_SHA256},
                {"2.0.1", StackRepresentationProvider.INSPECTED_NUMISMATIC_2_0_1_SHA256}
        }) {
            var noReforged = artifact("numismaticoverhaul", row[0], row[1],
                    "tallestred.numismaticoverhaul.mixin",
                    Set.of("tallestred.numismaticoverhaul.mixin.NUSlotMixin",
                            "tallestred.numismaticoverhaul.mixin.ninetynine.ItemStackHandlerMixin"));
            var d = StackRepresentationProvider.evaluateArtifacts(List.of(noReforged));
            assertEquals(StackRepresentationProvider.RUNIC, d.provider(), "NeoForge Reforged Again " + row[0]);
            assertTrue(d.ownsSaveCountWrites() && d.ownsCreativeDecode() && d.ownsCreativePlacement() && d.grantsPackMuleCapacity());
            assertTrue(d.safeDecodePath() && d.boundKnown());
            assertEquals(1, d.participants().size());
        }

        // 2. NeoForge Numismatic Overhaul: Neoforged 4.0.0 (notsosig) -> RUNIC (coexists cleanly with narrowed wrapper!)
        var no400 = artifact("numismaticoverhaul", "4.0.0",
                StackRepresentationProvider.INSPECTED_NUMISMATIC_4_0_0_SHA256,
                "notsosig.numismaticoverhaul.mixin",
                Set.of("notsosig.numismaticoverhaul.mixin.InvWrapperMixin",
                        "notsosig.numismaticoverhaul.mixin.NUSlotMixin",
                        "notsosig.numismaticoverhaul.mixin.TradeOfferMixin"));
        var dNo400 = StackRepresentationProvider.evaluateArtifacts(List.of(no400));
        assertEquals(StackRepresentationProvider.RUNIC, dNo400.provider());
        assertTrue(dNo400.ownsSaveCountWrites() && dNo400.grantsPackMuleCapacity());
        assertTrue(dNo400.owners().wrappers().contains("narrowed"));

        // 3. Upstack 1.0.1 negative control -> RUNIC
        var upstack = artifact("upstack", "1.0.1", StackRepresentationProvider.INSPECTED_UPSTACK_SHA256,
                "dev.upstack.mixin", Set.of("dev.upstack.mixin.ItemAccessor"));
        var dUpstack = StackRepresentationProvider.evaluateArtifacts(List.of(upstack));
        assertEquals(StackRepresentationProvider.RUNIC, dUpstack.provider());
        assertTrue(dUpstack.grantsPackMuleCapacity() && dUpstack.ownsSaveCountWrites());

        // 4. All Stacks Infinite 14.1.0.11 -> EXTERNAL_DELEGATED, legacy sidecars still readable
        var asi = artifact("allstacksinfinite", "14.1.0.11",
                StackRepresentationProvider.INSPECTED_ALL_STACKS_INFINITE_SHA256,
                "net.rexbeto.allstacksinfinite.mixin",
                Set.of("net.rexbeto.allstacksinfinite.mixin.ItemStackCodecMixin",
                        "net.rexbeto.allstacksinfinite.mixin.ServerGamePacketListenerImplMixin"));
        var dAsi = StackRepresentationProvider.evaluateArtifacts(List.of(asi));
        assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED, dAsi.provider());
        assertFalse(dAsi.ownsSaveCountWrites());
        assertTrue(dAsi.readsLegacyRunicSaves());
        assertFalse(dAsi.ownsCreativeDecode());
        assertFalse(dAsi.ownsCreativePlacement());
        assertFalse(dAsi.grantsPackMuleCapacity());

        // 5. Bigstacks 2.0.0 declaring internal version 1.0.0: matched by hash or mixin structure, rejected if spoofed
        var bigstacksByHash = artifact("bigstacks", "1.0.0",
                StackRepresentationProvider.INSPECTED_BIGSTACKS_SHA256, "", Set.of());
        assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED,
                StackRepresentationProvider.evaluateArtifacts(List.of(bigstacksByHash)).provider());
        var bigstacksByStructure = artifact("bigstacks", "1.0.0", "remapped",
                "com.bigstacks.mixin",
                Set.of("com.bigstacks.mixin.ExtraCodecsMixin", "com.bigstacks.mixin.ItemStackMixin",
                        "com.bigstacks.mixin.SlotMixin", "com.bigstacks.mixin.ContainerMixin"));
        assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED,
                StackRepresentationProvider.evaluateArtifacts(List.of(bigstacksByStructure)).provider());
        var bigstacksSpoofed = artifact("bigstacks", "1.0.0", "unrecognizedhash",
                "com.other.mixin", Set.of("com.other.mixin.SomethingMixin"));
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP,
                StackRepresentationProvider.evaluateArtifacts(List.of(bigstacksSpoofed)).provider());

        // 6. Stackcraft 1.21.1-0.6.0 (max 1,073,741,823) & Stack Size Tweaks 0.3.4+1.21 (max 1,000,000,000)
        var stackcraft = artifact("stackcraft", "1.21.1-0.6.0",
                StackRepresentationProvider.INSPECTED_STACKCRAFT_SHA256,
                "com.iactu.stackcraft.mixin",
                Set.of("com.iactu.stackcraft.mixin.ItemStackMixin", "com.iactu.stackcraft.mixin.DataComponentsMixin"));
        var dStackcraft = StackRepresentationProvider.evaluateArtifacts(List.of(stackcraft));
        assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED, dStackcraft.provider());
        assertEquals(1_073_741_823, dStackcraft.maxRepresentableCount());
        assertTrue(StackCapacityMath.representable(1_073_741_823L, dStackcraft));
        assertFalse(StackCapacityMath.representable(1_073_741_824L, dStackcraft));
        assertTrue(dStackcraft.readsLegacyRunicSaves());

        var sst = artifact("stacksizetweaks", "0.3.4+1.21",
                StackRepresentationProvider.INSPECTED_STACK_SIZE_TWEAKS_SHA256,
                "com.stacksizetweaks.mixin",
                Set.of("com.stacksizetweaks.mixin.ItemStackMixin", "com.stacksizetweaks.mixin.DataComponentsMixin"));
        var dSst = StackRepresentationProvider.evaluateArtifacts(List.of(sst));
        assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED, dSst.provider());
        assertEquals(1_000_000_000, dSst.maxRepresentableCount());
        assertTrue(StackCapacityMath.representable(1_000_000_000L, dSst));
        assertFalse(StackCapacityMath.representable(1_000_000_001L, dSst));

        // 7. Pairwise & 3-provider conflicts are order-independent
        List<StackRepresentationProvider.ArtifactMetadata> multi = new ArrayList<>(
                List.of(asi, bigstacksByHash, stackcraft, sst, no400));
        var baseline = StackRepresentationProvider.evaluateArtifacts(multi);
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, baseline.provider());
        assertFalse(baseline.boundKnown());
        assertFalse(baseline.grantsPackMuleCapacity());
        assertEquals(5, baseline.participants().size());
        Random rng = new Random(121);
        for (int i = 0; i < 20; i++) {
            Collections.shuffle(multi, rng);
            var shuffled = StackRepresentationProvider.evaluateArtifacts(multi);
            assertEquals(baseline.provider(), shuffled.provider());
            assertEquals(baseline.wireSignature(), shuffled.wireSignature());
            assertEquals(baseline.participants(), shuffled.participants());
            assertEquals(baseline.detail(), shuffled.detail());
        }
    }

    @Test
    void providerSelectionHandlesLegacyTwoArgEvaluator() {
        assertEquals(StackRepresentationProvider.RUNIC, StackRepresentationProvider.evaluate(null, null).provider());
        var biggerExact = StackRepresentationProvider.evaluate(
                new StackRepresentationProvider.DetectedMod(
                        StackRepresentationProvider.BIGGER_STACKS,
                        StackRepresentationProvider.VERIFIED_BIGGER_STACKS,
                        StackRepresentationProvider.INSPECTED_BIGGER_STACKS_SHA256),
                null);
        assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED, biggerExact.provider());

        var megaUnverified = StackRepresentationProvider.evaluate(null,
                new StackRepresentationProvider.DetectedMod(StackRepresentationProvider.MEGA_STACKS, "1.0.0", "abcd"));
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, megaUnverified.provider());
    }
}
