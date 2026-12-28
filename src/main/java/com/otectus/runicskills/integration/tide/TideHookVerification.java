package com.otectus.runicskills.integration.tide;

import com.otectus.runicskills.common.util.MixinHookVerification;
import com.otectus.runicskills.integration.HandsOnFishingPresence;
import com.otectus.runicskills.integration.common.*;
import org.objectweb.asm.tree.ClassNode;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import static com.otectus.runicskills.integration.common.IntegrationAvailability.*;

/** Verifies a real handler call after late-applying MixinExtras, not merely a merged method. */
public final class TideHookVerification {
    private record Pending(ClassNode mixin, ClassNode target) {}
    private static final Map<String, Pending> pending = new ConcurrentHashMap<>();
    private TideHookVerification() {}
    public static void record(String name, ClassNode mixin, ClassNode target) { pending.put(name.substring(name.lastIndexOf('.') + 1), new Pending(mixin, target)); }
    public static void probe() {
        var evidence = IntegrationRuntime.localEvidence().get(IntegrationModule.TIDE);
        if (evidence == null) return;
        boolean handsOnVerified = HandsOnFishingPresence.isVerified();
        boolean handsOnProbed = false;
        if (handsOnVerified) {
            try {
                HandsOnTideBridge.probe();
                handsOnProbed = true;
            } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
                handsOnProbed = false;
            }
        }

        // 1. Cast preparation
        String reason = "Native cast-preparation hook did not apply.";
        if (handsOnProbed && verifiedMixins("MixHandsOnTackleEntity", "MixHandsOnCatch")) {
            reason = "";
        } else {
            try {
                Class.forName("com.li64.tide.registries.items.TideFishingRodItem", false, TideHookVerification.class.getClassLoader());
                Pending node = pending.get("MixTideFishingRodItem");
                if (node != null) {
                    List<String> missing = MixinHookVerification.missingHandlers(node.mixin(), node.target());
                    if (missing.isEmpty()) reason = "";
                }
            } catch (ClassNotFoundException | LinkageError | RuntimeException ignored) {
                reason = "Native casting class could not load.";
            }
        }
        IntegrationRuntime.capability(IntegrationModule.TIDE, Capability.CAST_PREPARATION, reason);

        // 2. Catch commit & ordinary rod wear
        String catchReason = "Native cast/delivery/retrieval hooks did not all apply.";
        String wearReason = catchReason;
        if (handsOnProbed && verifiedMixins("MixHandsOnTackleEntity", "MixHandsOnLanding")) {
            try {
                TideNativeAccess.probe();
                catchReason = "";
                wearReason = HandsOnFishingPresence.ownsRodDurability()
                        ? "Hands-On Fishing owns fishing rods and disables rod durability wear."
                        : "";
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                catchReason = "Native Tide species API could not be verified for Hands-On Fishing.";
                wearReason = catchReason;
            }
        } else {
            try {
                TideNativeAccess.probe();
                boolean applied = verifiedMixins("MixTideCastLifecycle", "MixTideFishingHook");
                Pending retrieval = pending.get("MixTideFishingHook");
                applied &= retrieval != null && calls(retrieval.target(), "runicskills$observeDelivery") == 3
                        && calls(retrieval.target(), "runicskills$observeFish") == 1;
                if (applied) catchReason = "";
                if (net.minecraftforge.fml.ModList.get().isLoaded("fishingreal") || net.minecraftforge.fml.ModList.get().isLoaded("hybrid_aquatic"))
                    catchReason = "External fishing delivery acknowledgment has not been verified for this profile.";
                wearReason = HandsOnFishingPresence.ownsRodDurability()
                        ? "Hands-On Fishing owns fishing rods and disables rod durability wear."
                        : catchReason;
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                catchReason = "Native retrieval API could not be verified.";
                wearReason = catchReason;
            }
        }
        IntegrationRuntime.capability(IntegrationModule.TIDE, Capability.CATCH_COMMIT, catchReason);
        IntegrationRuntime.capability(IntegrationModule.TIDE, Capability.ORDINARY_WEAR, wearReason);

        // 3. Bait consumption
        String baitReason = "Native bait consumption hooks did not apply.";
        if (handsOnProbed && verifiedMixins("MixHandsOnLanding")) {
            try {
                TideBaitkeeper.probe();
                baitReason = "";
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                baitReason = "Native bait API could not be verified.";
            }
        } else {
            try {
                TideBaitkeeper.probe();
                Class.forName("com.li64.tide.data.rods.BaitContents$Mutable", false, TideHookVerification.class.getClassLoader());
                if (verifiedMixins("MixTideBaitLifecycle", "MixTideBaitContents")) baitReason = "";
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                baitReason = "Native bait API could not be verified.";
            }
        }
        IntegrationRuntime.capability(IntegrationModule.TIDE, Capability.BAIT_CONSUMPTION, baitReason);

        // 4. Normal success window / FishFight forgiveness
        String windowReason = "Native normal-window packet hook did not apply.";
        if (handsOnProbed && verifiedMixins("MixHandsOnCatch")) {
            windowReason = "";
        } else {
            try {
                TideNormalWindow.probe();
                Class.forName("com.li64.tide.data.minigame.FishCatchMinigame", false, TideHookVerification.class.getClassLoader());
                if (verifiedMixins("MixTideNormalWindow")) windowReason = "";
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                windowReason = "Native minigame API could not be verified.";
            }
        }
        IntegrationRuntime.capability(IntegrationModule.TIDE, Capability.NORMAL_WINDOW, windowReason);

        // 5. Journal & species weighting
        String journalReason = "Native journal API could not be verified.";
        String weightingReason = "Native species weighting hooks did not all apply.";
        try {
            TideJournalAccess.probe();
            journalReason = "";
            if (handsOnProbed && verifiedMixins("MixHandsOnCatchRoll", "MixTideSpeciesWeight")) {
                weightingReason = "";
            } else {
                Class.forName("com.li64.tide.data.TideFishingManager", false, TideHookVerification.class.getClassLoader());
                if (verifiedMixins("MixTideSpeciesRoll", "MixTideSpeciesWeight")) weightingReason = "";
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            journalReason = "Native journal API could not be verified.";
        } finally {
            pending.clear();
        }
        IntegrationRuntime.capability(IntegrationModule.TIDE, Capability.JOURNAL, journalReason);
        IntegrationRuntime.capability(IntegrationModule.TIDE, Capability.SPECIES_WEIGHTING, weightingReason);
    }

    private static boolean verifiedMixins(String... names) {
        for (String name : names) {
            Pending node = pending.get(name);
            if (node == null || !MixinHookVerification.missingHandlers(node.mixin(), node.target()).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static int calls(ClassNode target, String handler) {
        int count = 0;
        for (var method : target.methods) for (var instruction : method.instructions)
            if (instruction instanceof org.objectweb.asm.tree.MethodInsnNode call && target.name.equals(call.owner)
                    && (call.name.equals(handler) || call.name.endsWith("$" + handler))) count++;
        return count;
    }
}
