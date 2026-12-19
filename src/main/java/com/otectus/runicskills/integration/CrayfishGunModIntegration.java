package com.otectus.runicskills.integration;

import com.mrcrayfish.guns.event.GunFireEvent;
import com.otectus.runicskills.client.capability.ClientCapabilityAccess;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.integration.lock.LockAction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

/**
 * Gates MrCrayfish's Gun Mod firing on the {@code USE} lock of the gun in hand.
 *
 * <p>Same shape as {@link ScorchedGuns2Integration}, because Scorched Guns 2 is a fork of this mod:
 * {@link GunFireEvent.Pre} is posted on both logical sides before anything is committed, and the
 * server post runs on the server thread, where the client capability helper must not be called.
 */
public class CrayfishGunModIntegration {
    public static boolean isModLoaded() {
        return ModList.get().isLoaded("cgm");
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onGunFireEvent(GunFireEvent.Pre event) {
        Player player = event.getEntity();
        if (player.isCreative()) return;

        ItemStack itemStack = event.getStack();
        if (player.level().isClientSide()) {
            // Client prediction only, exactly as in ScorchedGuns2Integration.
            if (!ClientCapabilityAccess.canUseItemClient(itemStack)) {
                event.setCanceled(true);
            }
            return;
        }

        // Authoritative: this player's capability and this stack, notifying the shooter on refusal.
        SkillCapability capability = SkillCapability.get(player);
        if (capability != null && !capability.canUseItem(player, itemStack, LockAction.USE)) {
            event.setCanceled(true);
        }
    }
}
