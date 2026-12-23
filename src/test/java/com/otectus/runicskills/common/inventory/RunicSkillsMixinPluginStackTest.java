package com.otectus.runicskills.common.inventory;

import com.otectus.runicskills.mixin.RunicSkillsMixinPlugin;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class RunicSkillsMixinPluginStackTest {
    private static final String MIXIN_PKG = "com.otectus.runicskills.mixin.";
    private static final List<String> DELEGATED_MIXINS = List.of(
            "MixCreativeSlotCodec",
            "MixPackMulePacketListener",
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
    void unrelatedMixinsNeverEagerlyResolveStackOwnership() {
        var plugin = new RunicSkillsMixinPlugin();
        AtomicInteger calls = new AtomicInteger();
        var runic = StackRepresentationProvider.evaluateArtifacts(List.of());
        for (String mixin : INDEPENDENT_MIXINS) {
            assertTrue(plugin.shouldApplyMixinDecision("net.minecraft.Target", MIXIN_PKG + mixin, () -> {
                calls.incrementAndGet();
                return runic;
            }));
        }
        assertEquals(0, calls.get(), "Unrelated/independent mixins must not trigger early stack resolution");

        assertTrue(plugin.shouldApplyMixinDecision("net.minecraft.Target", MIXIN_PKG + "MixCreativeSlotCodec", () -> {
            calls.incrementAndGet();
            return runic;
        }));
        assertEquals(1, calls.get());
    }

    @Test
    void neoforgeNumismaticAndUpstackKeepRunicMixinsWhileGlobalProvidersDeferThem() {
        var plugin = new RunicSkillsMixinPlugin();
        var numis400 = StackRepresentationProvider.evaluateArtifacts(List.of(
                new StackRepresentationProvider.ArtifactMetadata(
                        "numismaticoverhaul", "4.0.0",
                        StackRepresentationProvider.INSPECTED_NUMISMATIC_4_0_0_SHA256,
                        "notsosig.numismaticoverhaul.mixin",
                        List.of("numismaticoverhaul.mixins.json"),
                        Set.of("notsosig.numismaticoverhaul.mixin.InvWrapperMixin",
                                "notsosig.numismaticoverhaul.mixin.NUSlotMixin"),
                        true)));
        assertEquals(StackRepresentationProvider.RUNIC, numis400.provider());
        for (String mixin : DELEGATED_MIXINS) {
            assertTrue(plugin.shouldApplyMixinDecision("net.minecraft.Target", MIXIN_PKG + mixin, () -> numis400),
                    mixin + " should remain active alongside NeoForge Numismatic 4.0.0");
        }

        var stackcraft = StackRepresentationProvider.evaluateArtifacts(List.of(
                new StackRepresentationProvider.ArtifactMetadata(
                        "stackcraft", "1.21.1-0.6.0",
                        StackRepresentationProvider.INSPECTED_STACKCRAFT_SHA256,
                        "com.iactu.stackcraft.mixin",
                        List.of("stackcraft.mixins.json"),
                        Set.of("com.iactu.stackcraft.mixin.ItemStackMixin",
                                "com.iactu.stackcraft.mixin.DataComponentsMixin"),
                        true)));
        var unresolved = StackRepresentationProvider.resolveFromSupplier(() -> null);
        for (var decision : List.of(stackcraft, unresolved)) {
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
        var megaPresent = StackRepresentationProvider.evaluate(null,
                new StackRepresentationProvider.DetectedMod("megastacks", "1.0.0", "abcd"));
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, megaPresent.provider());

        for (String mixin : DELEGATED_MIXINS) {
            assertFalse(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin, megaPresent::provider));
        }
        for (String mixin : INDEPENDENT_MIXINS) {
            assertTrue(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin, megaPresent::provider));
        }
    }

    @Test
    void stackModsAbsentKeepsRunicMixinsActiveAndNullLoadingListFailsClosed() {
        var plugin = new RunicSkillsMixinPlugin();
        var absent = StackRepresentationProvider.evaluateArtifacts(List.of());
        assertEquals(StackRepresentationProvider.RUNIC, absent.provider());

        var unresolved = StackRepresentationProvider.resolveFromSupplier(() -> null);
        for (String mixin : DELEGATED_MIXINS) {
            assertTrue(plugin.shouldApplyMixinDecision("net.minecraft.Target", MIXIN_PKG + mixin, () -> absent));
            assertTrue(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin),
                    mixin + " must be active when NeoForge LoadingModList has no foreign stack mods");
            assertFalse(plugin.shouldApplyMixinDecision("net.minecraft.Target", MIXIN_PKG + mixin, () -> unresolved),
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
                        "biggerstacks", "1.21.1-1.0.2",
                        "6621256ad2d6ecac7510a497667a98ff81d9d52a5f55d4810f6b19c74563dfc5"),
                null);
        var both = StackRepresentationProvider.evaluate(
                new StackRepresentationProvider.DetectedMod("biggerstacks", "1.21.1-1.0.2", "1111"),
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
