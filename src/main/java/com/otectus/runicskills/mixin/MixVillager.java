package com.otectus.runicskills.mixin;

import com.otectus.runicskills.common.inventory.VillagerTradePricing;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.IdentityHashMap;
import java.util.OptionalInt;

/**
 * The villager-trading perks (Haggler, Bookcraft, Linguist).
 *
 * <p>Per-player price adjustments are tracked and restored both when {@code updateSpecialPrices}
 * re-runs and when {@code resetSpecialPrices} runs on trade close, so reopening a villager never
 * double-discounts and a second customer never inherits a stale delta or overcharge.
 *
 * <p>When Numismatic Overhaul's {@code TradeOfferMixin} intercepts {@code MerchantOffer.getCostA()}
 * via {@code numismatic$reputation}, this hook runs after {@code VillagerEntityMixin.captureReputation}
 * (priority 1100) and applies a bounded proportional bronze discount through the fork's reputation
 * API unless {@code runecraftcore} already owns coin-trade discounts.
 */
@Mixin(value = Villager.class, priority = 1100)
public abstract class MixVillager {

    /** Tracks the per-offer vanilla specialPriceDiff delta we applied so we can undo it cleanly. */
    @Unique
    private final IdentityHashMap<MerchantOffer, Integer> runicskills$hagglerDeltas = new IdentityHashMap<>();

    /** Tracks original pre-Haggler numismatic$reputation values so close/reopen restores them cleanly. */
    @Unique
    private final IdentityHashMap<MerchantOffer, Integer> runicskills$numismaticRepBackups = new IdentityHashMap<>();

    @Inject(method = "resetSpecialPrices", at = @At("TAIL"))
    private void runicskills$clearHagglerOnReset(CallbackInfo info) {
        Villager self = (Villager) (Object) this;
        // Vanilla resetSpecialPrices already zeroed specialPriceDiff on every offer; do NOT
        // subtract old deltas on the next updateSpecialPrices or the next customer would be
        // overcharged by +discount.
        runicskills$hagglerDeltas.clear();
        runicskills$restoreNumismaticReputations(self);
    }

    @Inject(method = "updateSpecialPrices", at = @At("HEAD"))
    private void runicskills$resetHagglerDiscount(Player player, CallbackInfo info) {
        Villager self = (Villager) (Object) this;
        // Only undo deltas on offers that still exist on this villager.
        runicskills$hagglerDeltas.entrySet().removeIf(entry -> {
            if (!self.getOffers().contains(entry.getKey())) return true;
            entry.getKey().addToSpecialPriceDiff(-entry.getValue());
            return true;
        });
        runicskills$restoreNumismaticReputations(self);
    }

    @Inject(method = "updateSpecialPrices", at = @At("TAIL"))
    private void runicskills$applyHagglerDiscount(Player player, CallbackInfo info) {
        if (player == null) return;
        Villager self = (Villager) (Object) this;

        boolean haggling = RegistryPerks.HAGGLER != null && RegistryPerks.HAGGLER.get().isEnabled(player);
        boolean bookbinding = RegistryPerks.BOOKCRAFT != null
                && RegistryPerks.BOOKCRAFT.get().isEnabled(player);
        if (!haggling && !bookbinding) return;

        double hagglerPct = haggling
                ? RegistryPerks.HAGGLER.get().getActiveValue(player)[0] / 100.0D : 0.0D;
        double bookPct = bookbinding
                ? HandlerCommonConfig.HANDLER.instance().bookcraftPercent / 100.0D : 0.0D;
        boolean runecraftCoreLoaded = ModList.get().isLoaded("runecraftcore");
        boolean hasNumismaticBridge = VillagerTradePricing.hasNumismaticTradeOfferBridge();

        for (MerchantOffer offer : self.getOffers()) {
            double pct = hagglerPct + (runicskills$isBookTrade(offer) ? bookPct : 0.0D);
            if (pct <= 0.0D) continue;
            ItemStack baseCost = offer.getBaseCostA();
            if (VillagerTradePricing.isNumismaticCurrency(baseCost)) {
                if (runecraftCoreLoaded) continue;
                if (hasNumismaticBridge) {
                    OptionalInt currentRep = VillagerTradePricing.getOfferReputation(offer);
                    if (currentRep.isPresent()
                            && currentRep.getAsInt() != VillagerTradePricing.NUMISMATIC_NO_ADJUST_SENTINEL) {
                        long baseValue = VillagerTradePricing.readCurrencyStackValue(baseCost);
                        OptionalInt discountedRep = VillagerTradePricing.computeDiscountedNumismaticReputation(
                                baseValue, currentRep.getAsInt(), pct);
                        if (discountedRep.isPresent()
                                && VillagerTradePricing.setOfferReputation(offer, discountedRep.getAsInt())) {
                            runicskills$numismaticRepBackups.put(offer, currentRep.getAsInt());
                        }
                        continue;
                    }
                }
                int discount = VillagerTradePricing.computeStackCountCurrencyDiscount(baseCost.getCount(), pct);
                if (discount <= 0) continue;
                offer.addToSpecialPriceDiff(-discount);
                runicskills$hagglerDeltas.put(offer, -discount);
                continue;
            }
            int baseCount = baseCost.getCount();
            if (baseCount <= 1) continue;
            int discount = Math.min(Math.max((int) Math.floor(pct * baseCount), 1), baseCount - 1);
            if (discount <= 0) continue;
            offer.addToSpecialPriceDiff(-discount);
            runicskills$hagglerDeltas.put(offer, -discount);
        }
    }

    @Unique
    private void runicskills$restoreNumismaticReputations(Villager self) {
        runicskills$numismaticRepBackups.entrySet().removeIf(entry -> {
            if (!self.getOffers().contains(entry.getKey())) return true;
            VillagerTradePricing.setOfferReputation(entry.getKey(), entry.getValue());
            return true;
        });
    }

    /** True when the villager is paying for books — the trades Bookcraft makes more profitable. */
    @Unique
    private static boolean runicskills$isBookTrade(MerchantOffer offer) {
        ItemStack cost = offer.getBaseCostA();
        return cost.is(Items.BOOK) || cost.is(Items.WRITABLE_BOOK) || cost.is(Items.ENCHANTED_BOOK)
                || cost.is(ItemTags.BOOKSHELF_BOOKS);
    }

    @ModifyArg(method = "updateTrades",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/npc/Villager;addOffersFromItemListings("
                            + "Lnet/minecraft/world/item/trading/MerchantOffers;"
                            + "[Lnet/minecraft/world/entity/npc/VillagerTrades$ItemListing;I)V"),
            index = 2)
    private int runicskills$moreTradeOptions(int count) {
        Villager self = (Villager) (Object) this;
        Player customer = self.getTradingPlayer();
        if (customer == null) return count;
        if (RegistryPerks.LINGUIST == null || !RegistryPerks.LINGUIST.get().isEnabled(customer)) {
            return count;
        }
        int extra = (int) HandlerCommonConfig.HANDLER.instance().linguistAmplifier;
        return extra > 0 ? count + extra : count;
    }
}
