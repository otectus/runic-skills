package com.otectus.runicskills.mixin;

import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class RunicSkillsMixinPluginStackTest {
    private static final String MIXIN_PKG = "com.otectus.runicskills.mixin.";
    private static final List<String> DELEGATED_MIXINS = List.of(
            "MixPackMulePacketListener",
            "MixFriendlyByteBuf",
            "MixItemStackCount",
            "MixPackMuleMenu",
            "MixInvWrapper"
    );
    private static final List<String> INDEPENDENT_MIXINS = List.of(
            "MixItemStack",
            "MixSlot",
            "MixInventory",
            "MixPackMuleDrops",
            "MixAbstractContainerMenu"
    );

    @Test
    void unrelatedMixinsNeverTriggerStackResolution() {
        var plugin = new RunicSkillsMixinPlugin();
        AtomicInteger resolutions = new AtomicInteger();
        var runic = StackRepresentationProvider.evaluateArtifacts(List.of());
        for (String mixin : INDEPENDENT_MIXINS) {
            assertTrue(plugin.shouldApplyMixinDecision("net.minecraft.Target", MIXIN_PKG + mixin, () -> {
                resolutions.incrementAndGet();
                return runic;
            }), mixin + " must stay active");
        }
        assertEquals(0, resolutions.get(), "Unrelated/independent mixins must never eagerly resolve stack ownership");

        // Now ask about a stack-gated mixin -> must consult the supplier.
        assertTrue(plugin.shouldApplyMixinDecision("net.minecraft.Target", MIXIN_PKG + "MixItemStackCount", () -> {
            resolutions.incrementAndGet();
            return runic;
        }));
        assertEquals(1, resolutions.get());
    }

    @Test
    void numismaticAndAllStacksInfiniteDisableOverlappingMixinsAndKeepIndependentOnes() {
        var plugin = new RunicSkillsMixinPlugin();
        var numis202 = StackRepresentationProvider.evaluateArtifacts(List.of(
                new StackRepresentationProvider.ArtifactMetadata(
                        "numismaticoverhaul", "2.0.2",
                        StackRepresentationProvider.INSPECTED_NUMISMATIC_2_0_2_SHA256,
                        "tallestred.numismaticoverhaul.mixin",
                        List.of("numismaticoverhaul.mixins.json"),
                        Set.of("tallestred.numismaticoverhaul.mixin.ninetynine.ItemStackMixin",
                                "tallestred.numismaticoverhaul.mixin.ninetynine.FriendlyByteBufMixin",
                                "tallestred.numismaticoverhaul.mixin.ninetynine.ServerGamePacketListenerImplMixin"),
                        true)));
        assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED, numis202.provider());

        var asi = StackRepresentationProvider.evaluateArtifacts(List.of(
                new StackRepresentationProvider.ArtifactMetadata(
                        "allstacksinfinite", "14.3.0.11",
                        StackRepresentationProvider.INSPECTED_ALL_STACKS_INFINITE_SHA256,
                        "net.rexbeto.allstacksinfinite.mixin",
                        List.of("allstacksinfinite.mixins.json"),
                        Set.of("net.rexbeto.allstacksinfinite.mixin.ItemStackMixin",
                                "net.rexbeto.allstacksinfinite.mixin.ServerGamePacketListenerImplMixin"),
                        true)));
        assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED, asi.provider());

        var unresolved = StackRepresentationProvider.resolveFromSupplier(() -> null);
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, unresolved.provider());

        for (var decision : List.of(numis202, asi, unresolved)) {
            for (String mixin : DELEGATED_MIXINS) {
                assertFalse(plugin.shouldApplyMixinDecision("net.minecraft.Target", MIXIN_PKG + mixin, () -> decision),
                        mixin + " must be skipped under " + decision.primaryOwnerModId());
            }
            for (String mixin : INDEPENDENT_MIXINS) {
                assertTrue(plugin.shouldApplyMixinDecision("net.minecraft.Target", MIXIN_PKG + mixin, () -> decision),
                        mixin + " must stay active under " + decision.primaryOwnerModId());
            }
        }
    }

    @Test
    void megaStacksPresentDisablesOverlappingMixinsAndKeepsIndependentOnes() {
        var plugin = new RunicSkillsMixinPlugin();
        var megaExact = StackRepresentationProvider.evaluate(null,
                new StackRepresentationProvider.DetectedMod(
                        "megastacks", "1.0.0",
                        "7de5ec5648534a9b68f66541e5f4eaee9c922709eae363c76ace2e325cd9c8e8"));
        assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED, megaExact.provider());

        var megaUnverified = StackRepresentationProvider.evaluate(null,
                new StackRepresentationProvider.DetectedMod("megastacks", "2.0.0", "abcd"));
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, megaUnverified.provider());

        for (var selection : List.of(megaExact, megaUnverified)) {
            for (String mixin : DELEGATED_MIXINS) {
                assertFalse(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin, selection::provider));
            }
            for (String mixin : INDEPENDENT_MIXINS) {
                assertTrue(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin, selection::provider));
            }
        }
    }

    @Test
    void standaloneRunicDecisionKeepsAllRunicStackAndPackMuleMixinsActive() {
        var plugin = new RunicSkillsMixinPlugin();
        var absent = StackRepresentationProvider.evaluateArtifacts(List.of());
        assertEquals(StackRepresentationProvider.RUNIC, absent.provider());

        for (String mixin : DELEGATED_MIXINS) {
            assertTrue(plugin.shouldApplyMixinDecision("net.minecraft.Target", MIXIN_PKG + mixin, () -> absent),
                    mixin + " must be active when no foreign stack mod is installed");
            // Default entry point with null LoadingModList in unit tests must fail closed, never guess RUNIC.
            assertFalse(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin),
                    mixin + " must fail closed when LoadingModList is unavailable");
        }
        for (String mixin : INDEPENDENT_MIXINS) {
            assertTrue(plugin.shouldApplyMixinDecision("net.minecraft.Target", MIXIN_PKG + mixin, () -> absent));
            assertTrue(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin));
        }
    }

    @Test
    void biggerStacksAndCombinedOverlapDisableOverlappingMixinsAndKeepIndependentOnes() {
        var plugin = new RunicSkillsMixinPlugin();
        var biggerExact = StackRepresentationProvider.evaluate(
                new StackRepresentationProvider.DetectedMod(
                        "biggerstacks", "1.20.1-2026.06.17",
                        "70840af81e6f734a6ea9c5eecf1f540eb470e42ce8339a5f4cb381a3cfc36204"),
                null);
        var both = StackRepresentationProvider.evaluate(
                new StackRepresentationProvider.DetectedMod("biggerstacks", "1.20.1-2026.06.17", "1111"),
                new StackRepresentationProvider.DetectedMod("megastacks", "1.0.0", "2222"));

        for (var selection : List.of(biggerExact, both)) {
            for (String mixin : DELEGATED_MIXINS) {
                assertFalse(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin, selection::provider));
            }
            for (String mixin : INDEPENDENT_MIXINS) {
                assertTrue(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin, selection::provider));
            }
        }
    }
}
