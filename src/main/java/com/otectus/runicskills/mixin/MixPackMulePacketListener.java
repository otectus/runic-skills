package com.otectus.runicskills.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.otectus.runicskills.common.inventory.PlayerStackPolicy;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The creative inventory's slot writes, bounded by the destination's capacity.
 *
 * <p>1.21.1 accepts a creative slot write when {@code itemstack.getCount() <= itemstack.getMaxStackSize()}
 * (1.20.1 compared against a literal 64). That item-only bound would refuse every Pack Mule stack a
 * creative player moves, so the bound is the destination slot's own limit instead — the player
 * inventory slot's {@code getMaxStackSize(stack)}, which {@code MixSlot} extends for the owner — and the
 * owner's capacity for a creative drop ({@code slotNum < 0}, which {@code MixPackMuleDrops} then splits
 * into natural stacks). Vanilla's creative-only gate and slot range check stay in force.
 *
 * <p>Applied only while Pack Mule may grant capacity ({@code RunicSkillsMixinPlugin}).
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class MixPackMulePacketListener {
    @Shadow public ServerPlayer player;

    @WrapOperation(method = "handleSetCreativeModeSlot", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int runicskills$creativeLimit(ItemStack stack, Operation<Integer> original,
                                          ServerboundSetCreativeModeSlotPacket packet) {
        int index = packet.slotNum();
        if (index >= 1 && index < player.inventoryMenu.slots.size())
            return player.inventoryMenu.getSlot(index).getMaxStackSize(stack);
        return PlayerStackPolicy.capacity(player, stack);
    }
}
