package com.otectus.runicskills.mixin;

import com.otectus.runicskills.common.migration.LegacyForgeImport;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hands a loaded entity's compound to {@link LegacyForgeImport} after NeoForge has read its own
 * records ({@code NeoForgeData} and {@code neoforge:attachments}) and the subclass has read its
 * vanilla data, so a NeoForge record is always seen before a Forge one is considered.
 */
@Mixin(Entity.class)
public abstract class MixEntityLegacyImport {
    @Inject(method = "load(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"), require = 1)
    private void runicskills$importForgeData(CompoundTag compound, CallbackInfo ci) {
        LegacyForgeImport.apply((Entity) (Object) this, compound);
    }
}
