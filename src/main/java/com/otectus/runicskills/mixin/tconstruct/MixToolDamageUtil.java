package com.otectus.runicskills.mixin.tconstruct;

import com.otectus.runicskills.integration.tconstruct.TConstructWearBridge;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * The Runic wear stage, on a Tinkers' tool — the 3.11 shape.
 *
 * <p>Tinkers' deliberately keeps durability out of {@code ItemStack#hurt} — it stores damage in its
 * own NBT and refuses to let a broken tool be deleted — so the mixin that reduces vanilla wear
 * never sees a Tinkers' tool at all. This is the equivalent seam.
 *
 * <p><b>The call, not the method.</b> 3.11's {@code ToolDamageUtil.damage} first walks the tool's
 * modifiers through the {@code TOOL_DAMAGE} hook, each of which may reduce the amount or refuse the
 * loss entirely, and only then calls the private-in-spirit {@code directDamage} to commit it. That
 * one call is the point spec §5.2 names: after native modifiers have had their say, before the
 * ordinary loss is written. Redirecting the call rather than modifying the argument at HEAD is what
 * keeps the ordering — an argument changed at HEAD would be discounted first and then handed to
 * modifiers that expected the native number.
 *
 * <p><b>The policy is not here.</b> 3.12 moved the hook chain into a five-parameter overload
 * that carries a modifier cause, so that line has its own redirect, {@link MixToolDamageUtil312};
 * both forward to {@link TConstructWearBridge}, which holds the rules — ordinary use only, native
 * amount for an unidentified origin, one combined cap — so the two lines cannot drift apart.
 * The mixin plugin offers exactly one of the pair per detected profile.
 *
 * <p>String target and {@code remap = false}: Tinkers' classes are not obfuscated, so there is no
 * refmap entry to produce and no compile-time class reference to resolve on an install without it.
 * Gated in {@code RunicSkillsMixinPlugin} on presence, profile 3.11 and the config flag.
 */
@Mixin(targets = "slimeknights.tconstruct.library.tools.helper.ToolDamageUtil", remap = false)
public class MixToolDamageUtil {

    @Redirect(
            method = "damage(Lslimeknights/tconstruct/library/tools/nbt/IToolStackView;I"
                    + "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At(value = "INVOKE",
                    target = "Lslimeknights/tconstruct/library/tools/helper/ToolDamageUtil;"
                            + "directDamage(Lslimeknights/tconstruct/library/tools/nbt/IToolStackView;I"
                            + "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Z"),
            remap = false,
            require = 0, expect = 1)
    private static boolean runicskills$applyWearAvoidance(IToolStackView tool, int amount,
                                                          LivingEntity entity, ItemStack stack) {
        // Forwarded even at zero rather than short-circuited: directDamage already returns false for
        // a non-positive amount, and letting it decide keeps the "did this break the tool?" answer
        // in the one place that computes it.
        return ToolDamageUtil.directDamage(tool,
                TConstructWearBridge.ordinaryWear(amount, entity, stack), entity, stack);
    }
}
