package com.otectus.runicskills.integration;

import com.otectus.runicskills.client.capability.ClientCapabilityAccess;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.integration.lock.LockAction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import top.ribs.scguns.event.GunFireEvent;

/**
 * Gates Scorched Guns 2 firing on the {@code USE} lock of the gun in hand.
 *
 * <p>Scorched Guns posts {@link GunFireEvent.Pre} on <em>both</em> logical sides, each time before
 * it commits anything: on the client in {@code ShootingHandler.fire} ahead of the item cooldown and
 * the {@code C2SMessageShoot} packet, and on the server in {@code ServerPlayHandler.handleShoot}
 * ahead of the shoot-tracker cooldown, the projectile and the ammunition decrement. Cancelling the
 * client post therefore spends nothing and sends nothing; cancelling the server post refuses a
 * packet the client sent anyway (a stale sync, a modified client) without a cooldown or a bullet.
 *
 * <p>The server post runs on the server thread, from the shoot packet's queued work. Through 2.4.0
 * the handler asked {@link ClientCapabilityAccess} on that side too. A dedicated server cannot even
 * link that helper, because it needs the client-only {@code LocalPlayer} class, so every Survival
 * shot threw out of the handler before Scorched Guns fired anything, while Creative shots (which
 * skip the check) kept working; an integrated server judged every shooter, LAN guests included, by
 * the host's own skills. The server now decides from the firing player's own capability and the
 * actual weapon stack, and the client helper is confined to the client post.
 */
public class ScorchedGuns2Integration {

    public static boolean isModLoaded() {
        return ModList.get().isLoaded("scguns");
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onGunFireEvent(GunFireEvent.Pre event) {
        Player player = event.getEntity();
        if (player.isCreative()) return;

        ItemStack itemStack = event.getStack();
        if (player.level().isClientSide()) {
            // Client prediction only: shows the lock overlay and keeps the shoot packet (and the
            // client-side cooldown) from being spent on a shot the server would refuse.
            if (!ClientCapabilityAccess.canUseItemClient(itemStack)) {
                event.setCanceled(true);
            }
            return;
        }

        // Authoritative: this player's capability, this stack, the same USE rule every other
        // item interaction is held to (stack-aware providers first, then the typed gate, then
        // the legacy list). canUseItem notifies the shooter through SkillOverlayCP on refusal.
        SkillCapability capability = SkillCapability.get(player);
        if (capability != null && !capability.canUseItem(player, itemStack, LockAction.USE)) {
            event.setCanceled(true);
        }
    }
}
