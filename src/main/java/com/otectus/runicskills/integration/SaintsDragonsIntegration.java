package com.otectus.runicskills.integration;

import com.otectus.runicskills.common.combat.DamageMath;
import com.mojang.logging.LogUtils;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;

/**
 * Saints' Dragons integration.
 *
 * <p>Hosts event-handler code for Strength-tree perks gated on this mod.
 * DRACONIC_FURY is implemented in {@link #onLivingHurt}. GLADIATOR and
 * TROPHY_HUNTER are not mod-gated — they live in CombatEventHandler.
 *
 * <p>Loaded reflectively via {@code RunicSkills.tryLoadIntegration("saintsdragons", …)}
 * so the JVM never resolves Saints' Dragons API types when the mod is absent.
 *
 * <p>The {@link #isModLoaded()} guard inside the handler is defensive: the
 * bootstrap won't instantiate the class unless the mod is loaded, but the
 * R0 B6 hardening pattern keeps the guard inline as belt-and-braces against a
 * future refactor that changes the registration path.
 */
public class SaintsDragonsIntegration {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String MOD_ID = "saintsdragons";

    public static boolean isModLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    public SaintsDragonsIntegration() {
        LOGGER.debug("Saints' Dragons integration loaded; DRACONIC_FURY active.");
    }

    /**
     * Attacker-side hook for Strength-tree perks gated on Saints' Dragons.
     * Currently wires DRACONIC_FURY (bonus damage + secondary fire ignition with
     * a Saints'-Dragons draconic weapon). GLADIATOR and TROPHY_HUNTER are NOT
     * mod-gated — they live in CombatEventHandler (always-available).
     */
    @SubscribeEvent(priority = EventPriority.NORMAL)
    public void onLivingHurt(LivingHurtEvent event) {
        if (!isModLoaded()) return;
        Entity src = event.getSource().getEntity();
        if (!(src instanceof Player player) || player.isCreative() || player instanceof FakePlayer) return;
        LivingEntity target = event.getEntity();
        if (target == null) return;

        // DRACONIC_FURY — bonus % damage AND a secondary fire ignition when wielding
        // a Saints' Dragons draconic weapon. The lang is "Dragon-type weapon attacks
        // gain %s bonus fire damage" — interpreted as percent damage scaling + visible
        // fire effect on target. Detection by namespace + path-contains-draconic-substring
        // starts permissive (any Saints' Dragons item with a dragon-anatomy suffix); the
        // exact set can tighten after a first dev-client item enumeration.
        if (RegistryPerks.DRACONIC_FURY != null && RegistryPerks.DRACONIC_FURY.get().isEnabled(player)) {
            ItemStack main = player.getMainHandItem();
            if (IntegrationHelpers.itemFromMod(main, MOD_ID) && isDraconicWeapon(main)) {
                double pct = RegistryPerks.DRACONIC_FURY.get().getActiveValue(player)[0];
                float dmg = event.getAmount();
                event.setAmount(DamageMath.safeAmount(event.getAmount(), dmg + dmg * (float) (pct / 100.0)));
                // Fire-secondary: ignite for at least 2 s, scaling with rank percent.
                int seconds = Math.max(2, 2 + (int) (pct / 25.0));
                target.setSecondsOnFire(seconds);
            }
        }
    }

    /**
     * True if {@code stack} is an actual Saints' Dragons melee weapon ({@code dragonlord_sword},
     * {@code blood_tempest_katana}, {@code worldroot_sword}, {@code worldroot_axe}, or future
     * {@link TieredItem} / {@link TridentItem} weapons), excluding raw drops, binders, armor,
     * and consumables whose item paths contain dragon-anatomy nouns.
     */
    private static boolean isDraconicWeapon(ItemStack stack) {
        Item item = stack.getItem();
        if (item instanceof SwordItem || item instanceof AxeItem || item instanceof TridentItem) {
            return true;
        }
        if (!(item instanceof TieredItem)) {
            return false;
        }
        return IntegrationHelpers.itemPathContains(stack, "fang")
                || IntegrationHelpers.itemPathContains(stack, "claw")
                || IntegrationHelpers.itemPathContains(stack, "blade")
                || IntegrationHelpers.itemPathContains(stack, "spear")
                || IntegrationHelpers.itemPathContains(stack, "halberd")
                || IntegrationHelpers.itemPathContains(stack, "dragon");
    }
}
