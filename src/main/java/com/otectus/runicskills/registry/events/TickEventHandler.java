package com.otectus.runicskills.registry.events;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.network.packet.client.SyncSkillCapabilityCP;
import com.otectus.runicskills.registry.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.fml.common.Mod;

import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
@EventBusSubscriber(modid = RunicSkills.MOD_ID)
public class TickEventHandler {

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        // This handler had no logical-side guard at all, so every branch below also ran on the
        // client: it dropped and zeroed item stacks client-side, producing ghost items and a
        // desync that lasted until the next inventory packet (RS-060).
        if (event.getEntity().level().isClientSide()) return;
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) return;
        Player player = serverPlayer;

        if (!player.isCreative() && HandlerCommonConfig.HANDLER.instance().dropLockedItems) {
            { com.otectus.runicskills.common.capability.SkillCapability provider = com.otectus.runicskills.common.capability.SkillCapability.get(player); if (provider != null) {
                ItemStack hand = player.getMainHandItem();
                ItemStack offHand = player.getOffhandItem();
                if (!provider.canUseItem(player, hand, com.otectus.runicskills.integration.lock.LockAction.TAKE)) {
                    player.drop(hand.copy(), false);
                    hand.setCount(0);
                }
                if (!provider.canUseItem(player, offHand, com.otectus.runicskills.integration.lock.LockAction.TAKE)) {
                    player.drop(offHand.copy(), false);
                    offHand.setCount(0);
                }
            } }
        }

        { com.otectus.runicskills.common.capability.SkillCapability provider = com.otectus.runicskills.common.capability.SkillCapability.get(serverPlayer); if (provider != null) {
            provider.tickCooldowns();
            if (RegistryPerks.COUNTER_ATTACK == null
                    || !RegistryPerks.COUNTER_ATTACK.get().isEnabled(serverPlayer)) {
                provider.clearCounterAttack();
            }
            // The Counter Attack window is now the cooldown itself, so tickCooldowns() expires
            // it. All that is left here is retiring the retaliation bonus when it closes.
            // amplifyAttribute reports whether it actually changed anything, so the resync
            // happens once on the transition rather than every tick (RS-011).
            if (!provider.getCounterAttack()
                    && new RegistryAttributes.RegisterAttribute(serverPlayer, Attributes.ATTACK_DAMAGE,
                            0.0F, RegistryAttributes.COUNTER_ATTACK_UUID).amplifyAttribute(false)) {
                SyncSkillCapabilityCP.send(serverPlayer);
            }
        } }

        // These two rebuild an attribute modifier every tick. They are cheap now only because
        // amplifyAttribute returns early when the value is unchanged — before that, each call
        // removed and re-added the modifier, marking ARMOR and ATTACK_DAMAGE dirty and queueing
        // a clientbound attribute packet every tick, per player, for perks that rarely change
        // state (RS-010).
        if (RegistryPerks.ONE_HANDED != null) {
            // Read the real off-hand, not getOffhandItem: Better Combat's mixin on getItemBySlot
            // reports an empty off-hand for anyone holding a two-handed weapon, which turned
            // One-Handed — a perk for fighting with a hand free — into an unconditional bonus for
            // two-handed builds, shield and all.
            new RegistryAttributes.RegisterAttribute(serverPlayer, Attributes.ATTACK_DAMAGE, (float) RegistryPerks.ONE_HANDED.get().getActiveValue(serverPlayer)[0], RegistryAttributes.ONE_HANDED_UUID).amplifyAttribute((com.otectus.runicskills.common.combat.TwoHandedWielding.realOffhand(serverPlayer).isEmpty() && RegistryPerks.ONE_HANDED.get().isEnabled(serverPlayer)));
        }
        if (RegistryPerks.DIAMOND_SKIN != null) {
            new RegistryAttributes.RegisterAttribute(serverPlayer, Attributes.ARMOR, (float) RegistryPerks.DIAMOND_SKIN.get().getActiveValue(serverPlayer)[1], RegistryAttributes.DIAMOND_SKIN_UUID).amplifyAttribute((serverPlayer.isShiftKeyDown() && RegistryPerks.DIAMOND_SKIN.get().isEnabled(serverPlayer)));
        }

        if (serverPlayer.getHealth() > serverPlayer.getMaxHealth())
            serverPlayer.setHealth(serverPlayer.getMaxHealth());

        if (RegistryPerks.CAT_EYES != null) {
            new RegistryEffects.AddEffect(serverPlayer, RegistryPerks.CAT_EYES.get().isEnabled(player), MobEffects.NIGHT_VISION).add(210);
        }
        if (RegistryPerks.DIAMOND_SKIN != null) {
            new RegistryEffects.AddEffect(serverPlayer, RegistryPerks.DIAMOND_SKIN.get().isEnabled(player), MobEffects.DAMAGE_RESISTANCE).add(210, (int) (RegistryPerks.DIAMOND_SKIN.get().getActiveValue(serverPlayer)[0] - 1.0D));
        }
    }

    @SubscribeEvent
    public static void onPlayerTickLow(PlayerTickEvent.Post event) {
        if (!event.getEntity().level().isClientSide()) {
            Player player = event.getEntity();
            if (player instanceof ServerPlayer serverPlayer && serverPlayer.tickCount % 200 == 0) {
                RegistryTitles.syncTitles(serverPlayer);
            }
        }
    }
}
