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
 * The Runic wear stage, on a Tinkers' tool — the 3.12 shape.
 *
 * <p>Read from 3.12.0.220 and 3.12.1.231: {@code damage(IToolStackView, int, LivingEntity,
 * ItemStack)} is now a one-line delegate that passes {@code ModifierId.EMPTY} to a five-parameter
 * overload, and it is that overload that walks the {@code TOOL_DAMAGE} hooks (renamed
 * {@code beforeDamageTool}) and commits through {@code directDamage}. {@link MixToolDamageUtil}'s
 * redirect, written for the 3.11 body, therefore matches nothing on this line — which is exactly
 * what the 2.4.0 report "Tinkering durability perks appear ineffective on Tinkers' tools" was:
 * every pack on 3.12 had no wear seam at all. This redirect is the same seam at the same point
 * in the method that now holds it.
 *
 * <p><b>The cause is deliberately not consulted.</b> The fifth parameter names the modifier that
 * asked for the damage, or {@code EMPTY} for ordinary mining, melee and launches. It is not an
 * action, and reading it would give the two lines different answers for the same swing, so the
 * policy stays with {@link TConstructWearBridge} and {@code RunicActionContext} exactly as on 3.11.
 *
 * <p>A separate class rather than a second handler in {@link MixToolDamageUtil} because the mixin
 * plugin gates per class: the profile offers this one on 3.12 and that one on 3.11, so each line
 * sees exactly one applied handler and the hook ledger can hold either to account without having
 * to understand alternatives. String target and {@code remap = false}, like the rest of the package.
 */
@Mixin(targets = "slimeknights.tconstruct.library.tools.helper.ToolDamageUtil", remap = false)
public class MixToolDamageUtil312 {

    @Redirect(
            method = "damage(Lslimeknights/tconstruct/library/tools/nbt/IToolStackView;I"
                    + "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;"
                    + "Lslimeknights/tconstruct/library/modifiers/ModifierId;)Z",
            at = @At(value = "INVOKE",
                    target = "Lslimeknights/tconstruct/library/tools/helper/ToolDamageUtil;"
                            + "directDamage(Lslimeknights/tconstruct/library/tools/nbt/IToolStackView;I"
                            + "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Z"),
            remap = false,
            require = 0, expect = 1)
    private static boolean runicskills$applyWearAvoidance(IToolStackView tool, int amount,
                                                          LivingEntity entity, ItemStack stack) {
        return ToolDamageUtil.directDamage(tool,
                TConstructWearBridge.ordinaryWear(amount, entity, stack), entity, stack);
    }
}
