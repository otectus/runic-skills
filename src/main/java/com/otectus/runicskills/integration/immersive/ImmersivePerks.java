package com.otectus.runicskills.integration.immersive;

import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.perks.Perk;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/**
 * The one place the Immersive perks are asked whether they apply.
 *
 * <p>A perk of an absent mod is {@code null} in {@code RegistryPerks} (conditional registration), so
 * every bridge would otherwise repeat the null check; and {@code enableImmersivePerks} is the master
 * switch that makes all of them inert at once while leaving them registered, which is the toggle
 * shape every other integration in this mod uses.
 */
public final class ImmersivePerks {
    private ImmersivePerks() {
    }

    /** Whether {@code perk} exists, is switched on, and is active for {@code player}. */
    public static boolean enabled(@Nullable RegistryObject<Perk> perk, Player player) {
        if (perk == null || player == null) return false;
        if (!HandlerCommonConfig.HANDLER.instance().enableImmersivePerks) return false;
        Perk resolved = perk.get();
        return resolved != null && resolved.isEnabled(player);
    }

    /** The player's rank in a ranked perk, or 0 when it does not apply. */
    public static int rank(@Nullable RegistryObject<Perk> perk, Player player) {
        return enabled(perk, player) ? perk.get().getPlayerRank(player) : 0;
    }
}
