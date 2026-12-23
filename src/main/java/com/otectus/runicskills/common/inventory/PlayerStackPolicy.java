package com.otectus.runicskills.common.inventory;

import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Capacity belongs to an explicit inventory owner and destination, never to an Item singleton.
 *
 * <p>Foreign policy comes first. Whatever another mod has decided about an item — a larger limit,
 * a smaller one, an exclusion, a specialized slot, or an item-specific override raising a formerly
 * non-64 item to 64 — stands as it is. Pack Mule only ever considers an ordinary vanilla-64 item
 * in a slot the player owns. When another mod owns the count representation, Pack Mule capacity is
 * deferred rather than layered on top of it.
 */
public final class PlayerStackPolicy {
    private static final Map<Item, Integer> BASELINE_MAX_STACK_SIZES = new ConcurrentHashMap<>();
    private static final ThreadLocal<Boolean> CHECKING_SLOT_PLACE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private PlayerStackPolicy() {}

    /**
     * Captures every registered item's baseline maximum stack size before server-start mods can
     * mutate individual items (for example raising formerly nonstackable or 16-stack items to 64).
     */
    public static void snapshotBaselineMaxStackSizes() {
        BASELINE_MAX_STACK_SIZES.clear();
        for (Item item : ForgeRegistries.ITEMS.getValues()) {
            if (item == null) continue;
            try {
                @SuppressWarnings("deprecation")
                int max = item.getMaxStackSize();
                BASELINE_MAX_STACK_SIZES.put(item, max);
            } catch (RuntimeException ignored) {
                // Leave unrecorded if an item cannot report its default max stack size yet.
            }
        }
    }

    /** Test helper to simulate an item whose registered baseline differed from its live max stack size. */
    public static void recordBaselineMaxStackSizeForTest(Item item, int baselineMaxStackSize) {
        if (item != null) BASELINE_MAX_STACK_SIZES.put(item, baselineMaxStackSize);
    }

    /** Test helper to reset baseline max stack size overrides. */
    public static void clearBaselineForTest() {
        BASELINE_MAX_STACK_SIZES.clear();
    }

    public static boolean isDeferred() {
        return !StackRepresentationProvider.decision().grantsPackMuleCapacity();
    }

    /** Short human-readable label naming the mod/condition that deferred Pack Mule capacity. */
    public static String deferralProviderLabel() {
        return StackRepresentationProvider.decision().primaryOwnerLabel();
    }

    /** Why Pack Mule capacity is unavailable, or empty when it is available. */
    public static String deferralReason() {
        var decision = StackRepresentationProvider.decision();
        return decision.grantsPackMuleCapacity() ? ""
                : "another mod owns the stack representation (" + decision.provider() + "): "
                        + decision.detail();
    }

    /**
     * The player's saved Pack Mule rank (0..3) regardless of whether Pack Mule is currently
     * deferred by an external stack provider. Used for UI and status reporting.
     */
    public static int learnedRank(Player owner) {
        if (owner == null || owner instanceof FakePlayer || !RegistryPerks.PACK_MULE.isPresent()) return 0;
        var capability = safeCapability(owner);
        if (capability == null) return 0;
        return Math.max(0, Math.min(3, capability.getPerkRank(RegistryPerks.PACK_MULE.get())));
    }

    /** Effective Pack Mule rank granting capacity (0 whenever deferred, disabled, or unlearned). */
    public static int rank(Player owner) {
        // External-policy-first: ask before the perk, the config or the capability, so no caller can
        // reach a Runic-granted capacity through a path that skipped this question.
        if (!StackRepresentationProvider.decision().grantsPackMuleCapacity()) return 0;
        if (owner == null || owner instanceof FakePlayer || !HandlerCommonConfig.HANDLER.instance().enablePackMule
                || !RegistryPerks.PACK_MULE.isPresent()) return 0;
        var perk = RegistryPerks.PACK_MULE.get();
        if (!perk.isEnabled(owner)) return 0;
        var capability = safeCapability(owner);
        if (capability == null) return 0;
        int rank = Math.min(3, capability.getPerkRank(perk));
        while (rank > 0 && capability.getSkillLevel(perk.getSkill()) < perk.getLevelForRank(rank)) rank--;
        return Math.max(0, rank);
    }

    private static com.otectus.runicskills.common.capability.SkillCapability safeCapability(Player owner) {
        try {
            return com.otectus.runicskills.common.capability.SkillCapability.get(owner);
        } catch (RuntimeException ignored) {
            // Guard missing/unattached capabilities during early entity initialization.
            return null;
        }
    }

    public static boolean eligible(ItemStack stack) {
        if (!StackRepresentationProvider.decision().grantsPackMuleCapacity()) return false;
        // An effective maximum that is not the vanilla 64 was decided by somebody else — a foreign
        // provider expanding it, a lower native limit, a nonstackable item — and stands as it is.
        if (stack == null || stack.isEmpty() || stack.getMaxStackSize() != 64 || stack.isDamageableItem()) return false;
        // Respect item-specific overrides that raised a formerly nonstackable or 16-stack item to 64.
        Integer baseline = BASELINE_MAX_STACK_SIZES.get(stack.getItem());
        if (baseline != null && baseline != 64) return false;
        // Explicitly exclude the four Numismatic Overhaul currency items even if another mod
        // changes their effective maximum to 64 (no broad namespace exclusion).
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (VillagerTradePricing.isNumismaticCurrencyId(id)) return false;

        if (stack.getTag() != null && (stack.getTag().contains("BlockEntityTag") || stack.getTag().contains("Items"))) return false;
        try {
            if (stack.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent()
                    || stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).isPresent()
                    || stack.getCapability(ForgeCapabilities.ENERGY).isPresent()) return false;
            // Capabilities can carry identity/contents without exposing one of the common handlers.
            if (stack.serializeNBT().contains("ForgeCaps")) return false;
        } catch (RuntimeException ignored) {
            // If capability inspection fails during initialization, conservatively treat as ineligible.
            return false;
        }
        for (String exclusion : HandlerCommonConfig.HANDLER.instance().packMuleExclusions) {
            if (exclusion == null) continue;
            if (exclusion.startsWith("#")) {
                ResourceLocation tag = ResourceLocation.tryParse(exclusion.substring(1));
                if (tag != null && stack.is(TagKey.create(Registries.ITEM, tag))) return false;
            } else if (id != null && id.toString().equals(exclusion)) return false;
        }
        return true;
    }

    public static int capacity(Player owner, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;
        int natural = stack.getMaxStackSize();
        int rank = rank(owner);
        return StackCapacityMath.capacity(natural, rank > 0 && eligible(stack), rank);
    }

    public static boolean playerSlot(Inventory inventory, int index) {
        return inventory != null && index >= 0 && (index < 36 || index == 40);
    }

    public static int capacity(Inventory inventory, int index, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;
        return playerSlot(inventory, index) ? capacity(inventory.player, stack) : stack.getMaxStackSize();
    }

    /** Only a normal player slot that accepts the item can grow. Subclasses' narrower limits remain authoritative. */
    public static int capacity(Slot slot, ItemStack stack, int nativeLimit) {
        // The slot's own answer is final when the perk is deferred.
        if (!StackRepresentationProvider.decision().grantsPackMuleCapacity()) return nativeLimit;
        if (slot == null || stack == null || stack.isEmpty() || nativeLimit < 64) return nativeLimit;
        if (!(slot.container instanceof Inventory inventory) || !playerSlot(inventory, slot.getContainerSlot())) {
            return nativeLimit;
        }
        if (slot.getClass() != Slot.class && !safeMayPlace(slot, stack)) return nativeLimit;
        int granted = capacity(inventory.player, stack);
        return granted > nativeLimit ? granted : nativeLimit;
    }

    private static boolean safeMayPlace(Slot slot, ItemStack stack) {
        if (CHECKING_SLOT_PLACE.get()) return true;
        CHECKING_SLOT_PLACE.set(Boolean.TRUE);
        try {
            return slot.mayPlace(stack);
        } catch (RuntimeException ignored) {
            return false;
        } finally {
            CHECKING_SLOT_PLACE.set(Boolean.FALSE);
        }
    }
}
