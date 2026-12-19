package com.otectus.runicskills.gametest;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.events.PerkEffectsHandler;
import com.otectus.runicskills.registry.perks.Perk;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Arcane Barrier grants the absorption it describes on 1.21.1, where absorption is capped by
 * {@code generic.max_absorption} (0 by default), and takes it away again with the perk.
 */
@GameTestHolder(RunicSkills.MOD_ID)
@PrefixGameTestTemplate(false)
public class ArcaneBarrierGameTest {
    private static final String EMPTY = "empty";

    private static void tickOnce(PerkEffectsHandler handler, ServerPlayer player, int tick) {
        player.tickCount = tick;
        handler.onAttributeTick(new PlayerTickEvent.Post(player));
    }

    @GameTest(template = EMPTY)
    public static void theBarrierIsGrantedCappedAndWithdrawn(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.connectedServerPlayer(helper, "arcane_barrier");
        SkillCapability capability = SkillCapability.get(player);
        if (capability == null) throw new GameTestAssertException("player has no Runic Skills attachment");
        Perk perk = RegistryPerks.ARCANE_BARRIER.get();
        capability.setSkillLevel(perk.getSkill(), Math.max(1, perk.requiredLevel));
        capability.setPerkRank(perk, 1);
        if (!perk.isEnabled(player)) throw new GameTestAssertException("the fixture could not enable Arcane Barrier");
        double[] values = perk.getActiveValue(player);
        float want = values.length > 0 ? (float) values[0] : 0f;
        if (want <= 0f) throw new GameTestAssertException("Arcane Barrier has no positive value to grant (" + want + ")");

        PerkEffectsHandler handler = new PerkEffectsHandler();
        tickOnce(handler, player, 20);
        if (Math.abs(player.getAbsorptionAmount() - want) > 1e-4f) {
            throw new GameTestAssertException("Arcane Barrier granted " + player.getAbsorptionAmount()
                    + " absorption; its value is " + want + " (generic.max_absorption is "
                    + player.getMaxAbsorption() + ")");
        }

        // Spent barrier is restored on the next pass, and never beyond the barrier.
        player.setAbsorptionAmount(0.5f);
        tickOnce(handler, player, 40);
        tickOnce(handler, player, 60);
        if (Math.abs(player.getAbsorptionAmount() - want) > 1e-4f) {
            throw new GameTestAssertException("a spent barrier was topped up to " + player.getAbsorptionAmount() + ", not " + want);
        }

        // The Absorption effect keeps its own share on top of the barrier's capacity.
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 0));
        tickOnce(handler, player, 80);
        if (player.getMaxAbsorption() < want + 4f - 1e-4f) {
            throw new GameTestAssertException("the barrier's capacity displaced the Absorption effect's: max "
                    + player.getMaxAbsorption());
        }
        player.removeAllEffects();

        // Losing the perk withdraws both the capacity and whatever barrier is left.
        capability.setPerkRank(perk, 0);
        tickOnce(handler, player, 100);
        if (player.getAttributeValue(Attributes.MAX_ABSORPTION) != 0.0 || player.getAbsorptionAmount() != 0f) {
            throw new GameTestAssertException("without the perk the player kept max absorption "
                    + player.getAttributeValue(Attributes.MAX_ABSORPTION) + " and absorption " + player.getAbsorptionAmount());
        }
        helper.succeed();
    }
}
