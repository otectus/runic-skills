package com.otectus.runicskills.client.capability;

import com.otectus.runicskills.client.gui.OverlaySkillGui;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryCapabilities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;

import javax.annotation.Nullable;

/**
 * Client-side bridge for obtaining the local player's {@link SkillCapability}.
 * Call {@link #register()} during FMLClientSetupEvent.
 */
public final class ClientCapabilityAccess {

    private ClientCapabilityAccess() {}

    public static void register() {
        SkillCapability.LOCAL_SUPPLIER = ClientCapabilityAccess::localCapability;
        // Common rendering code (a skill's rank band and locked icon, the no-argument perk checks)
        // asks the per-player hooks about the local player through this (2.4.0).
        com.otectus.runicskills.common.progression.SkillCapHooks.localPlayer = () -> Minecraft.getInstance().player;
    }

    @Nullable
    public static SkillCapability localCapability() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return null;
        return com.otectus.runicskills.common.capability.SkillCapability.get(player);
    }

    /**
     * Client-side item-use check for gun-mod integrations and PointBlank.
     * Shows the skill-lock overlay when the player lacks the required level.
     */
    public static boolean canUseItemClient(ItemStack item) {
        if (!HandlerCommonConfig.HANDLER.instance().enableItemLocks) return true;
        SkillCapability cap = localCapability();
        if (cap == null) return true;
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(item.getItem());
        if (key == null) return true;
        Boolean typed = cap.typedVerdict(Minecraft.getInstance().player,
                com.otectus.runicskills.integration.lock.GateTarget.item(key),
                com.otectus.runicskills.integration.lock.LockAction.USE, false);
        if (Boolean.FALSE.equals(typed)) {
            OverlaySkillGui.showWarning(key.toString());
            return false;
        }
        return true;
    }
}
