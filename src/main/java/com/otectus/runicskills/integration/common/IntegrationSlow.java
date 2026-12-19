package com.otectus.runicskills.integration.common;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.*;
import java.util.function.BooleanSupplier;

import net.neoforged.neoforge.event.tick.ServerTickEvent;
/** A real 10% effect (vanilla Slowness I is 15%), sharing one contribution across these Powers. */
@EventBusSubscriber(modid=RunicSkills.MOD_ID)
public final class IntegrationSlow {
    public static final DeferredRegister<MobEffect> EFFECTS=DeferredRegister.create(BuiltInRegistries.MOB_EFFECT,RunicSkills.MOD_ID);
    public static final DeferredHolder<MobEffect, MobEffect> SLOW=EFFECTS.register("integration_slow",SlowEffect::new);
    private record Grant(SkillCapability owner,String id,BooleanSupplier active) {}
    private static final Map<LivingEntity,Grant> GRANTS=new WeakHashMap<>();
    private static final class SlowEffect extends MobEffect {
        SlowEffect() {
            super(MobEffectCategory.HARMFUL,0x6D91A6);
            // Forge-era modifier UUID 7a170000-0000-4000-8000-000000000915; effect modifiers are not persisted.
            addAttributeModifier(Attributes.MOVEMENT_SPEED,ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID,"effect/integration_slow"),-.10,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }
    }
    private IntegrationSlow() {}
    public static boolean apply(ServerPlayer player,LivingEntity target,String id,int ticks,BooleanSupplier active) {
        if(target==null || !target.isAlive() || !WeaponCombat.eligible(player,target) || !active.getAsBoolean()
                || target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) || GRANTS.size()>=4096 && !GRANTS.containsKey(target)
                || !target.canBeAffected(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,Math.min(40,ticks))))return false;
        if(!target.addEffect(new MobEffectInstance(SLOW,Math.max(1,Math.min(40,ticks)),0,false,false,true),player))return false;
        GRANTS.put(target,new Grant(SkillCapability.get(player),id,active));return true;
    }
    public static void clear(SkillCapability owner,String id) {
        if(net.neoforged.fml.util.thread.EffectiveSide.get().isClient())return;
        var it=GRANTS.entrySet().iterator();
        while(it.hasNext()) {var e=it.next(); if(e.getValue().owner==owner && (id==null || id.equals(e.getValue().id))) {e.getKey().removeEffect(SLOW);it.remove();}}
    }
    @SubscribeEvent public static void nativeSlow(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Added e) {
        if(!e.getEntity().level().isClientSide && e.getEffectInstance().getEffect().is(MobEffects.MOVEMENT_SLOWDOWN) && GRANTS.containsKey(e.getEntity())) {
            e.getEntity().removeEffect(SLOW);GRANTS.remove(e.getEntity());
        }
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post e) {
        var it=GRANTS.entrySet().iterator();
        while(it.hasNext()) {
            var entry=it.next();var entity=entry.getKey();
            if(entity.isRemoved() || !entity.isAlive() || entity.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) || !entry.getValue().active.getAsBoolean()) {
                entity.removeEffect(SLOW);it.remove();
            } else if(!entity.hasEffect(SLOW))it.remove();
        }
    }
    @SubscribeEvent public static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) {clear(SkillCapability.get(e.getEntity()),null);}
    @SubscribeEvent public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e) {
        for(var entity:GRANTS.keySet())entity.removeEffect(SLOW);GRANTS.clear();
    }
}
