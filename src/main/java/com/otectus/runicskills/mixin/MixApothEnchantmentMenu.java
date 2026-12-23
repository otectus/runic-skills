package com.otectus.runicskills.mixin;

import com.otectus.runicskills.common.actions.EnchantingLoreOutcome;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryAttributes;
import com.otectus.runicskills.registry.RegistryPerks;
import dev.shadowsoffire.apothic_enchanting.table.ApothEnchantmentMenu;
import dev.shadowsoffire.apothic_enchanting.table.EnchantmentTableStats;
import dev.shadowsoffire.apothic_enchanting.util.MiscUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Enchanting Power and Enchanting Lore perks under Apothic Enchanting ({@code apothic_enchanting}
 * 1.6.4, menu {@code dev.shadowsoffire.apothic_enchanting.table.ApothEnchantmentMenu}).
 *
 * <p>Only applied to the verified Apothic Enchanting artifact ({@code HookProfiles.APOTHIC_ENCHANTING}),
 * so every selector uses strict {@code require = 1} and is audited by {@code checkMixinTargets}:
 * <ul>
 *   <li>{@code lambda$gatherStats$2}: adds {@code ENCHANTING_POWER} to table eterna before
 *       {@code StatsPayload} is sent.</li>
 *   <li>{@code lambda$slotsChanged$1}: discounts {@code costs[0..2]} for Enchanter's Insight and
 *       Experienced Enchanter immediately before {@code broadcastChanges()}, so clients receive
 *       the exact discounted offers in one sync.</li>
 *   <li>{@code lambda$clickMenuButton$0}: runs immediately after {@code Player.awardStat(Stats.ENCHANT_ITEM)},
 *       which executes strictly once per committed enchant (never on empty lists or aborted
 *       infusions), applying Lapis Conservation, exact-point Elder Knowledge via
 *       {@link MiscUtil#getExpCostForSlot(int, int)}, Enchantment Insight, and Tome of Knowledge.</li>
 * </ul>
 */
@Pseudo
@Mixin(value = ApothEnchantmentMenu.class, remap = false)
public abstract class MixApothEnchantmentMenu {

    @Shadow
    protected EnchantmentTableStats stats;

    @Shadow
    @Final
    protected Player player;

    @Inject(method = "lambda$gatherStats$2(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Ldev/shadowsoffire/apothic_enchanting/table/ApothEnchantmentMenu;",
            at = @At(value = "FIELD",
                    target = "Ldev/shadowsoffire/apothic_enchanting/table/ApothEnchantmentMenu;stats:Ldev/shadowsoffire/apothic_enchanting/table/EnchantmentTableStats;",
                    opcode = Opcodes.PUTFIELD,
                    shift = At.Shift.AFTER),
            require = 1)
    private void runicskills$addEnchantingPower(
            CallbackInfoReturnable<ApothEnchantmentMenu> cir) {
        if (this.player == null || this.stats == null) return;
        double bonus = this.player.getAttributeValue(RegistryAttributes.ENCHANTING_POWER);
        if (!(bonus > 0)) return;
        float eterna = this.stats.eterna() + (float) Math.min(1024.0, Math.floor(bonus));
        this.stats = new EnchantmentTableStats(eterna, this.stats.quanta(), this.stats.arcana(),
                this.stats.clues(), this.stats.blacklist(), this.stats.treasure(), this.stats.stable());
    }

    @Inject(method = "lambda$slotsChanged$1(Lnet/minecraft/world/Container;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Ldev/shadowsoffire/apothic_enchanting/table/ApothEnchantmentMenu;",
            at = @At(value = "INVOKE",
                    target = "Ldev/shadowsoffire/apothic_enchanting/table/ApothEnchantmentMenu;broadcastChanges()V"),
            require = 1)
    private void runicskills$discountOffers(Container container, Level level, BlockPos pos,
                                            CallbackInfoReturnable<ApothEnchantmentMenu> cir) {
        if (this.player == null) return;

        double reduction = 0.0;
        if (RegistryPerks.ENCHANTERS_INSIGHT != null
                && RegistryPerks.ENCHANTERS_INSIGHT.get().isEnabled(this.player)) {
            double[] values = RegistryPerks.ENCHANTERS_INSIGHT.get().getActiveValue(this.player);
            if (values.length > 0) reduction += values[0] / 100.0;
        }
        if (RegistryPerks.EXPERIENCED_ENCHANTER != null
                && RegistryPerks.EXPERIENCED_ENCHANTER.get().isEnabled(this.player)) {
            reduction += HandlerCommonConfig.HANDLER.instance().experiencedEnchanterPercent / 100.0;
        }
        if (reduction <= 0.0) return;
        reduction = Math.min(0.80, reduction);

        EnchantmentMenu menu = (EnchantmentMenu) (Object) this;
        for (int slot = 0; slot < menu.costs.length; slot++) {
            if (menu.costs[slot] <= 0) continue;
            menu.costs[slot] = Math.max(1, (int) Math.round(menu.costs[slot] * (1.0 - reduction)));
        }
    }

    @Inject(method = "lambda$clickMenuButton$0(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;IILnet/minecraft/world/item/ItemStack;ILnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Player;awardStat(Lnet/minecraft/resources/ResourceLocation;)V",
                    shift = At.Shift.AFTER),
            require = 1)
    private void runicskills$refundAfterEnchanting(Player clicker, ItemStack itemToEnchant,
                                                   int slot, int levelCost,
                                                   ItemStack lapisStack, int lapisCost,
                                                   Level level, BlockPos pos,
                                                   CallbackInfo ci) {
        if (clicker == null || level == null || level.isClientSide()) return;

        EnchantingLoreOutcome.lapisConservation(clicker, lapisCost);
        if (levelCost > 0) {
            int xpCharged = MiscUtil.getExpCostForSlot(levelCost, slot);
            EnchantingLoreOutcome.elderKnowledgePoints(clicker, xpCharged);
        }
        EnchantmentMenu menu = (EnchantmentMenu) (Object) this;
        EnchantingLoreOutcome.improveResult(clicker, menu.getSlot(0).getItem());
    }
}
