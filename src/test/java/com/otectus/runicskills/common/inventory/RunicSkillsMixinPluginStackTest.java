package com.otectus.runicskills.common.inventory;

import com.otectus.runicskills.mixin.RunicSkillsMixinPlugin;
import org.junit.jupiter.api.Test;

import java.util.List;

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
    void megaStacksPresentDisablesOverlappingMixinsAndKeepsIndependentOnes() {
        var plugin = new RunicSkillsMixinPlugin();
        var megaPresent = StackRepresentationProvider.evaluate(null,
                new StackRepresentationProvider.DetectedMod("megastacks", "1.0.0", "abcd"));
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, megaPresent.provider());

        for (String mixin : DELEGATED_MIXINS) {
            assertFalse(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin, megaPresent::provider),
                    mixin + " must be skipped under " + megaPresent.provider());
        }
        for (String mixin : INDEPENDENT_MIXINS) {
            assertTrue(plugin.shouldApplyMixin("net.minecraft.Target", MIXIN_PKG + mixin, megaPresent::provider),
                    mixin + " must stay active under " + megaPresent.provider());
        }
    }

    @Test
    void stackModsAbsentKeepsAllRunicStackAndPackMuleMixinsActive() {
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
                        "1.21.1-1.0.2",
                        "6621256ad2d6ecac7510a497667a98ff81d9d52a5f55d4810f6b19c74563dfc5"),
                null);
        assertEquals(StackRepresentationProvider.EXTERNAL_DELEGATED, biggerExact.provider());
        var both = StackRepresentationProvider.evaluate(
                new StackRepresentationProvider.DetectedMod("biggerstacks", "1.21.1-1.0.2", "1111"),
                new StackRepresentationProvider.DetectedMod("megastacks", "1.0.0", "2222"));
        assertEquals(StackRepresentationProvider.UNSUPPORTED_OVERLAP, both.provider());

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
