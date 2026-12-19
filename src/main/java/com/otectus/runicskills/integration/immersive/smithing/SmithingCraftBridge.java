package com.otectus.runicskills.integration.immersive.smithing;

import com.otectus.immersivesmithing.api.event.ItemSmithedEvent;
import com.otectus.immersivesmithing.quality.QualityData;
import com.otectus.runicskills.common.crafting.CraftOperationKind;
import com.otectus.runicskills.common.crafting.CraftResultTransformer;
import com.otectus.runicskills.common.crafting.CraftingExecutionGuard;
import com.otectus.runicskills.common.util.ProcRoll;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.immersive.ImmersivePerks;
import com.otectus.runicskills.integration.immersive.ImmersivePowers;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * What a quench at the Smith's Trough is worth to a Runic Skills player.
 *
 * <p>{@code ItemSmithedEvent} is posted after quality and the maker's mark are written and before the
 * piece reaches the inventory, with the live stack, so everything here edits the piece in place:
 *
 * <ol>
 *   <li>the quality perks (Second Heat rescues a Faulty piece; True Temper and Keen Edge add to the two
 *       scores of a sound one) and the Quenching Breath window, which spares a Faulty piece once;</li>
 *   <li>the crafting perks the forge otherwise bypasses — Tinker's Touch, Weapon Smith and Tool Smith —
 *       through the same {@link CraftResultTransformer} a crafting table's result goes through;</li>
 *   <li>experience, which Immersive Smithing awards none of, scaled by quality and by metal used.</li>
 * </ol>
 *
 * <p>Bonus-copy perks (Assembly Line and its kind) are deliberately not routed: a quality-stamped piece
 * carries NBT and is unstackable, and {@code CraftRewardPolicy} refuses both on purpose.
 */
public final class SmithingCraftBridge {

    @SubscribeEvent
    public void onSmithed(ItemSmithedEvent event) {
        if (!SmithingBootstrap.enabled()) return;
        ServerPlayer smith = event.getEntity();
        if (smith == null || smith instanceof FakePlayer) return;
        ItemStack result = event.getItem();
        if (result.isEmpty()) return;
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();

        QualityData quality = QualityData.get(result).orElse(event.getQuality());
        quality = temper(smith, quality, cfg);
        quality.apply(result);

        // The crafting perks, on the seam the forge replaced. The guard is the same one the vanilla
        // dispatcher holds around a commit, so a transform that fires a craft event cannot re-enter.
        if (!CraftingExecutionGuard.isReentrant()) {
            try (CraftingExecutionGuard.Scope ignored = CraftingExecutionGuard.enter()) {
                CraftResultTransformer.transform(smith, result, CraftOperationKind.MANUFACTURE);
            }
        }
        if (!quality.faulty()) {
            com.otectus.runicskills.registry.perks.ConvergencePerk.tryAward(smith, result);
        }

        int xp = experience(cfg, quality, event.getMetalUnits());
        if (xp > 0 && event.getTroughPos() != null) {
            ExperienceOrb.award(smith.serverLevel(), Vec3.atCenterOf(event.getTroughPos()).add(0, 0.6, 0), xp);
        }

        // Quenching Breath opens on fine work: Fine or better on both aspects, and not Faulty.
        if (!quality.faulty() && quality.forgeScore() >= 70 && quality.anvilScore() >= 70
                && ImmersivePowers.active(smith, RegistryPowers.IMS_QUENCHING_BREATH)) {
            ImmersivePowers.openWindow(smith, RegistryPowers.IMS_QUENCHING_BREATH);
        }
    }

    /** The quality perks and the Quenching Breath rescue, in the order a smith would want them. */
    static QualityData temper(ServerPlayer smith, QualityData quality, HandlerCommonConfig cfg) {
        boolean faulty = quality.faulty();
        if (faulty && ImmersivePerks.enabled(RegistryPerks.IMS_SECOND_HEAT, smith)
                && ProcRoll.rollsPercent(cfg.imsSecondHeatPercent)) {
            faulty = false;
        }
        if (faulty && ImmersivePowers.spendWindow(smith, RegistryPowers.IMS_QUENCHING_BREATH)) {
            faulty = false;
        }
        int forge = quality.forgeScore();
        int anvil = quality.anvilScore();
        if (!faulty) {
            if (ImmersivePerks.enabled(RegistryPerks.IMS_TRUE_TEMPER, smith)) forge = Math.min(100, forge + cfg.imsTrueTemperPoints);
            if (ImmersivePerks.enabled(RegistryPerks.IMS_KEEN_EDGE, smith)) anvil = Math.min(100, anvil + cfg.imsKeenEdgePoints);
        }
        return new QualityData(forge, anvil, faulty);
    }

    /**
     * Experience for a quench: the configured amount at a score of 50, half at 0, one and a half at
     * 100, times how much metal went in (an ingot's worth is 1, a block's worth caps at 4). Faulty work
     * pays nothing; Runic's own experience bonus applies on pickup as it does to every orb.
     */
    static int experience(HandlerCommonConfig cfg, QualityData quality, int metalUnits) {
        int base = cfg.immersiveSmithingExperience;
        if (base <= 0 || quality.faulty()) return 0;
        double factor = 0.5 + quality.overallScore() / 100.0;
        double metal = Math.max(1.0, Math.min(4.0, metalUnits / 9.0));
        return Math.max(1, (int) Math.round(base * factor * metal));
    }
}
