package com.otectus.runicskills.mixin;

import com.otectus.runicskills.common.inventory.StackRepresentationProvider;
import org.junit.jupiter.api.Test;

import java.util.List;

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
    void megaStacksPresentDisablesOverlappingMixinsAndKeepsIndependentOnes() {
        var plugin = new RunicSkillsMixinPlugin();
        var megaExact = StackRepresentationProvider.evaluate(null,
                new StackRepresentationProvider.DetectedMod(
                        "megastacks",
                        "1.0.0",
                        "7de5ec5648534a9b68f66541e5f4eaee9c922709eae363c76ace2e325cd9c8e8"));
        assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED, megaExact.provider());

        var megaUnverified = StackRepresentationProvider.evaluate(null,
                new StackRepresentationProvider.DetectedMod(
                        "megastacks", "2.0.0", "abcd"));
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, megaUnverified.provider());

        for (var selection : List.of(megaExact, megaUnverified)) {
            for (String mixin : DELEGATED_MIXINS) {
                assertFalse(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin, selection::provider),
                        mixin + " must be skipped under " + selection.provider());
            }
            for (String mixin : INDEPENDENT_MIXINS) {
                assertTrue(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin, selection::provider),
                        mixin + " must stay active under " + selection.provider());
            }
        }
    }

    @Test
    void megaStacksAbsentKeepsAllRunicStackAndPackMuleMixinsActive() {
        var plugin = new RunicSkillsMixinPlugin();
        var absent = StackRepresentationProvider.evaluate(null, null);
        assertEquals(StackRepresentationProvider.RUNIC, absent.provider());

        for (String mixin : DELEGATED_MIXINS) {
            assertTrue(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin, absent::provider),
                    mixin + " must be active when no foreign stack mod is installed");
            assertTrue(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin),
                    mixin + " must be active through the default entry point when absent");
        }
        for (String mixin : INDEPENDENT_MIXINS) {
            assertTrue(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin, absent::provider));
            assertTrue(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin));
        }
    }

    @Test
    void biggerStacksAndCombinedOverlapDisableOverlappingMixinsAndKeepIndependentOnes() {
        var plugin = new RunicSkillsMixinPlugin();
        var biggerExact = StackRepresentationProvider.evaluate(
                new StackRepresentationProvider.DetectedMod(
                        "biggerstacks",
                        "1.20.1-2026.06.17",
                        "70840af81e6f734a6ea9c5eecf1f540eb470e42ce8339a5f4cb381a3cfc36204"),
                null);
        var both = StackRepresentationProvider.evaluate(
                new StackRepresentationProvider.DetectedMod(
                        "biggerstacks",
                        "1.20.1-2026.06.17",
                        "1111"),
                new StackRepresentationProvider.DetectedMod(
                        "megastacks",
                        "1.0.0",
                        "2222"));

        for (var selection : List.of(biggerExact, both)) {
            for (String mixin : DELEGATED_MIXINS) {
                assertFalse(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin, selection::provider),
                        mixin + " must be skipped under " + selection.provider());
            }
            for (String mixin : INDEPENDENT_MIXINS) {
                assertTrue(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin, selection::provider),
                        mixin + " must stay active under " + selection.provider());
            }
        }
    }
}
