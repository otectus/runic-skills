package com.otectus.runicskills.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.otectus.runicskills.common.inventory.StackCapacityMath;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lets a creative player's Pack Mule stack cross the wire without letting the wire decide its size.
 *
 * <p>{@code ServerboundSetCreativeModeSlotPacket} is the one item packet that decodes through
 * {@code ItemStack#validatedStreamCodec} (the anonymous {@code ItemStack$3}): after the lossless VarInt
 * read it re-encodes the stack with {@code ItemStack.CODEC}, whose count field is 1..99, and a failure
 * is a {@code DecoderException} — the client is disconnected. A creative player rearranging an
 * inventory that holds a 200-stack would be kicked.
 *
 * <p>The validation still runs, on the same stack with its count brought within the codec's range, so
 * every component is checked exactly as before; only the count bound is lifted, and only up to
 * {@link StackCapacityMath#MAX_SERIALIZED_COUNT}. Decoding happens without a player, so it authorizes
 * nothing: {@code MixPackMulePacketListener} decides on the server thread, against the destination slot
 * and the sender's own rank, whether the count may be placed at all.
 *
 * <p>Applied only while Runic Skills owns the count representation ({@code RunicSkillsMixinPlugin}).
 */
@Mixin(targets = "net.minecraft.world.item.ItemStack$3")
public abstract class MixCreativeSlotCodec {
    private static final int CODEC_MAX_COUNT = 99;

    @SuppressWarnings({"rawtypes", "unchecked"})
    @WrapOperation(method = "decode(Lnet/minecraft/network/RegistryFriendlyByteBuf;)Lnet/minecraft/world/item/ItemStack;",
            require = 1, at = @At(value = "INVOKE",
            target = "Lcom/mojang/serialization/Codec;encodeStart(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;"))
    private DataResult runicskills$validateIdentity(Codec codec, DynamicOps ops, Object value, Operation<DataResult> original) {
        var decision = com.otectus.runicskills.common.inventory.StackRepresentationProvider.decision();
        if (decision.ownsCreativeDecode() && decision.ownsCreativePlacement()
                && value instanceof ItemStack stack && stack.getCount() > CODEC_MAX_COUNT
                && stack.getCount() <= StackCapacityMath.MAX_SERIALIZED_COUNT) {
            return original.call(codec, ops, stack.copyWithCount(CODEC_MAX_COUNT));
        }
        return original.call(codec, ops, value);
    }
}
