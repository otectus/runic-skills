package com.otectus.runicskills.mixin;

import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryAttributes;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The enchanting-table perks.
 *
 * <p><b>The compounding bug (RS10-015).</b> Enchanter's Insight used to discount {@code costs[id]}
 * at the head of {@code clickMenuButton}, writing the reduced number back into the array vanilla
 * validates and charges from. Every click discounted the already-discounted value, so repeating a
 * rejected button — which a client can do freely — walked any offer down to 1 before vanilla ever
 * checked whether the action was legal. Worse, the discount was invisible: the client had been sent
 * the original number, so the price shown and the price paid disagreed.
 *
 * <p>Both problems have the same cause and the same fix. Discounting belongs where the offers are
 * <em>generated</em>, not where they are spent: {@code slotsChanged} recomputes all three costs from
 * scratch whenever the input changes, so a discount applied there cannot accumulate, and the reduced
 * value is the one synced to the client and the one charged. The clue enchantments are derived
 * before this runs, so a discount makes enchanting cheaper without making it weaker.
 */
@Mixin(EnchantmentMenu.class)
public abstract class MixEnchantmentMenu {

    @Shadow
    @Final
    public int[] costs;

    @Shadow
    @Final
    private Container enchantSlots;

    /** Whoever opened this table. One menu belongs to one player for its whole lifetime. */
    @Unique
    private Player runicskills$user;

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
            at = @At("RETURN"))
    private void runicskills$captureUser(int containerId, Inventory inventory,
                                         ContainerLevelAccess access, CallbackInfo ci) {
        this.runicskills$user = inventory.player;
    }

    /**
     * The Enchanting Power passive, which had a registered attribute, a texture and a tooltip and
     * was read by nothing (HIGH-05).
     *
     * <p>Vanilla derives the three offers from one number — the bookshelf count — inside the
     * {@code slotsChanged} lambda, and hands it to {@code getEnchantmentCost} as the {@code power}
     * argument. Adding the passive there is what "counts as extra bookshelves" means: the costs,
     * the clue enchantments and the final enchantment list all follow from it, so a single argument
     * change moves every downstream number consistently.
     *
     * <p>The synthetic lambda is the only place power feeds offer generation, hence the target. Both
     * of its names are spelled out because the annotation processor cannot help here: synthetic
     * methods are invisible to {@code javax.lang.model}, so no refmap entry is generated for the
     * selector and a single name would resolve in exactly one of the two environments. The
     * development name came from {@code javap -p} on the mapped {@code EnchantmentMenu}; the
     * production name is its SRG counterpart, {@code m_39483_}, read from
     * {@code srg_to_official_1.20.1.tsrg} against the same descriptor. {@code remap = false} keeps
     * the processor from rewriting the selector; the {@code @At} target is remapped as usual.
     *
     * <p>Vanilla clamps power to 15 immediately afterwards, so the passive only matters below a
     * full shelf ring. Clamping here as well, to the attribute's own 0..1024 range, keeps a hostile
     * config from overflowing the addition.
     */
    @ModifyArg(method = {
                    "lambda$slotsChanged$0(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V",
                    "m_39483_(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"
            },
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getEnchantmentCost(Lnet/minecraft/util/RandomSource;IILnet/minecraft/world/item/ItemStack;)I",
                    remap = true),
            index = 2,
            remap = false,
            require = 1)
    private int runicskills$addEnchantingPower(int power) {
        Player player = this.runicskills$user;
        if (player == null) return power;
        double bonus = player.getAttributeValue(RegistryAttributes.ENCHANTING_POWER.get());
        if (!(bonus > 0)) return power;
        return power + (int) Math.min(1024.0, Math.floor(bonus));
    }

    /**
     * Applies the cost perks to the three offers, once, as they are produced.
     *
     * <p>Enchanter's Insight and Experienced Enchanter stack additively and are clamped well below
     * free: an offer that cost nothing would let a player enchant indefinitely at level zero.
     */
    @Inject(method = "slotsChanged", at = @At("RETURN"))
    private void runicskills$discountOffers(Container container, CallbackInfo ci) {
        Player player = this.runicskills$user;
        if (player == null) return;

        double reduction = 0.0;
        if (RegistryPerks.ENCHANTERS_INSIGHT != null
                && RegistryPerks.ENCHANTERS_INSIGHT.get().isEnabled(player)) {
            double[] values = RegistryPerks.ENCHANTERS_INSIGHT.get().getActiveValue(player);
            if (values.length > 0) reduction += values[0] / 100.0;
        }
        if (RegistryPerks.EXPERIENCED_ENCHANTER != null
                && RegistryPerks.EXPERIENCED_ENCHANTER.get().isEnabled(player)) {
            reduction += HandlerCommonConfig.HANDLER.instance().experiencedEnchanterPercent / 100.0;
        }
        if (reduction <= 0.0) return;
        reduction = Math.min(0.80, reduction);

        for (int slot = 0; slot < this.costs.length; slot++) {
            if (this.costs[slot] <= 0) continue;   // an empty offer stays empty
            this.costs[slot] = Math.max(1, (int) Math.round(this.costs[slot] * (1.0 - reduction)));
        }
    }

    /**
     * Lapis Conservation and Elder Knowledge, both of which pay out only on an enchant that actually
     * happened — hence {@code RETURN} with the result checked, rather than the head of the method.
     */
    @Inject(method = "clickMenuButton", at = @At("RETURN"))
    private void runicskills$refundAfterEnchanting(Player player, int id,
                                                   CallbackInfoReturnable<Boolean> cir) {
        if (!Boolean.TRUE.equals(cir.getReturnValue())) return;
        if (player == null || player.level().isClientSide()) return;
        // Vanilla has already consumed id+1 lapis and costs[id] levels (the discounted figure the
        // player was actually charged). The bodies live in EnchantingLoreOutcome, shared with the
        // Immersive Enchanting ritual bridge, whose adapter never calls this method.
        com.otectus.runicskills.common.actions.EnchantingLoreOutcome.lapisConservation(player, id + 1);
        if (id >= 0 && id < this.costs.length) {
            com.otectus.runicskills.common.actions.EnchantingLoreOutcome.elderKnowledge(player, this.costs[id]);
        }
        // The enchanted item is in slot 0 — for a book vanilla has already swapped it for an
        // enchanted one — and only carries enchantments if the enchant actually happened.
        com.otectus.runicskills.common.actions.EnchantingLoreOutcome.improveResult(player, this.enchantSlots.getItem(0));
    }
}
