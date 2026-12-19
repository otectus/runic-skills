package com.otectus.runicskills.common.inventory;

import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Capacity belongs to an explicit inventory owner and destination, never to an Item singleton.
 *
 * <p>Foreign policy comes first (reference document §4.5). Whatever another mod has decided about an
 * item — a larger limit, a smaller one, an exclusion, a specialized slot — is the answer, and Pack
 * Mule only ever considers an ordinary item that is still sitting at the vanilla 64 in a slot the
 * player owns. When another mod owns the count representation at all, the perk is deferred rather
 * than layered on top of it; {@code /skills locks representation} reports that it was and why.
 */
public final class PlayerStackPolicy {
    private PlayerStackPolicy() {}
    /** Why Pack Mule capacity is unavailable, or empty when it is available. */
    public static String deferralReason() {
        var provider = StackRepresentationProvider.selected();
        return provider.grantsPackMuleCapacity() ? ""
                : "another mod owns the stack representation (" + provider + "): "
                        + StackRepresentationProvider.selectionDetail();
    }
    public static int rank(Player owner) {
        // External-policy-first: ask before the perk, the config or the capability, so no caller can
        // reach a Runic-granted capacity through a path that skipped this question.
        if (!StackRepresentationProvider.selected().grantsPackMuleCapacity()) return 0;
        if (owner == null || owner instanceof FakePlayer || !HandlerCommonConfig.HANDLER.instance().enablePackMule
                || !RegistryPerks.PACK_MULE.isBound() || !RegistryPerks.PACK_MULE.get().isEnabled(owner)) return 0;
        var perk = RegistryPerks.PACK_MULE.get();
        int rank = Math.min(3, perk.getPlayerRank(owner));
        var capability = com.otectus.runicskills.common.capability.SkillCapability.get(owner);
        while (rank > 0 && capability.getSkillLevel(perk.getSkill()) < perk.getLevelForRank(rank)) rank--;
        return rank;
    }
    /**
     * Vanilla components that hold per-instance contents or state: the 1.21 forms of 1.20.1's
     * {@code BlockEntityTag}, {@code Items}, bundle contents, bees, loaded projectiles and stored
     * entities. Most of these items do not stack at all; listing them keeps the rule independent of
     * whatever another mod sets their maximum to.
     */
    private static final java.util.List<net.minecraft.core.component.DataComponentType<?>> STATEFUL_COMPONENTS = java.util.List.of(
            net.minecraft.core.component.DataComponents.CONTAINER,
            net.minecraft.core.component.DataComponents.BUNDLE_CONTENTS,
            net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA,
            net.minecraft.core.component.DataComponents.CONTAINER_LOOT,
            net.minecraft.core.component.DataComponents.BEES,
            net.minecraft.core.component.DataComponents.CHARGED_PROJECTILES,
            net.minecraft.core.component.DataComponents.ENTITY_DATA,
            net.minecraft.core.component.DataComponents.BUCKET_ENTITY_DATA,
            net.minecraft.core.component.DataComponents.LOCK);

    public static boolean eligible(ItemStack stack) {
        if (!StackRepresentationProvider.selected().grantsPackMuleCapacity()) return false;
        // An effective maximum that is not the vanilla 64 was decided by somebody else — a foreign
        // provider expanding it, a lower native limit, a nonstackable item — and stands as it is.
        // The checks below are what keeps this from being inferred from getMaxStackSize() alone:
        // an externally stackable container, spellbook or capability carrier is still not ordinary
        // cargo just because its current maximum happens to read 64.
        if (stack.isEmpty() || stack.getMaxStackSize() != 64 || stack.isDamageableItem()) return false;
        // Component-era exclusions (NeoForge 1.21.1). Contents and block-entity state are per-instance
        // inventory, the same thing BlockEntityTag and Items marked on 1.20.1, so a stack carrying them
        // never grows past its natural limit.
        if (STATEFUL_COMPONENTS.stream().anyMatch(stack::has)) return false;
        var custom = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (custom != null && (custom.contains("BlockEntityTag") || custom.contains("Items"))) return false;
        // A component another mod added to this stack is state this policy cannot read. The vanilla
        // metadata components (a name, lore, a colour, enchantments) are ordinary and immutable; a
        // stack in its item's default state has an empty patch and is always ordinary.
        for (var entry : stack.getComponentsPatch().entrySet()) {
            var key = net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(entry.getKey());
            if (key == null || !"minecraft".equals(key.getNamespace())) return false;
        }
        if ((stack.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.ITEM) != null)
                || (stack.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM) != null)
                || (stack.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM) != null)) return false;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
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
        int natural = stack.getMaxStackSize();
        int rank = rank(owner);
        return StackCapacityMath.capacity(natural, rank > 0 && eligible(stack), rank);
    }
    public static boolean playerSlot(Inventory inventory, int index) { return index >= 0 && (index < 36 || index == 40); }
    public static int capacity(Inventory inventory, int index, ItemStack stack) {
        return playerSlot(inventory, index) ? capacity(inventory.player, stack) : stack.getMaxStackSize();
    }
    /** Only a normal player slot can grow. Subclasses' narrower limits remain authoritative. */
    public static int capacity(Slot slot, ItemStack stack, int nativeLimit) {
        // The slot's own answer is final when the perk is deferred. Without this, an item a foreign
        // provider stacks to a thousand would drag a 64-limited slot up with it, which is this mod
        // raising a limit it no longer has any business raising.
        if (!StackRepresentationProvider.selected().grantsPackMuleCapacity()) return nativeLimit;
        if (!(slot.container instanceof Inventory inventory) || !playerSlot(inventory, slot.getContainerSlot())
                || nativeLimit < 64) return nativeLimit;
        return Math.max(nativeLimit, capacity(inventory.player, stack));
    }
}
