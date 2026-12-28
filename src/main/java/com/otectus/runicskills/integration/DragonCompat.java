package com.otectus.runicskills.integration;

import com.otectus.runicskills.common.combat.DamageMath;
import com.otectus.runicskills.common.combat.RunicHurtEvent;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryPerks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Set;

/**
 * Harmonizes dragon-themed combat, defense, weapon, heart, and hatchling-taming perks across
 * Ice and Fire and Saint's Dragons from a single subscriber so installing both mods never double-procs.
 *
 * <p>Resolves NeoForge {@link PartEntity} hitboxes back to their parent entity before checking entity
 * types or tags, and respects Ice and Fire's live {@code enableIceAndFireIntegration} toggle.</p>
 */
public final class DragonCompat {
    public static final String ICE_AND_FIRE_MOD_ID = "iceandfire";
    public static final String EPIC_KNIGHTS_IAF_MOD_ID = "epic_knights_ice_and_fire";
    public static final String SAINTS_DRAGONS_MOD_ID = "saintsdragons";

    private static final class Tags {
        static final TagKey<EntityType<?>> SAINTS_DRAGONS = TagKey.create(
                Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(SAINTS_DRAGONS_MOD_ID, "dragons"));
    }

    public static TagKey<EntityType<?>> saintsDragonsTag() {
        return Tags.SAINTS_DRAGONS;
    }

    private static final Set<String> SAINTS_DRAGON_PATHS = Set.of(
            "raevyx", "cindervane", "sylvestria", "varasuchus", "stegonaut",
            "volitans", "nulljaw", "atroxiia", "hakuguma", "ignivorus"
    );

    private static final Set<String> ICE_AND_FIRE_DRAGON_DAMAGE = Set.of(
            "iceandfire:dragon_fire", "iceandfire:dragon_ice", "iceandfire:dragon_lightning"
    );

    private static final Set<String> SAINTS_DRAGON_DAMAGE = Set.of(
            "saintsdragons:dragon_attack",
            "saintsdragons:dragon_lightning_followup",
            "saintsdragons:raevyx_lightning"
    );

    public DragonCompat() {
    }

    /** Unwraps nested {@link PartEntity} hitboxes (e.g. dragon wings/tails/heads) to the parent entity. */
    @Nullable
    public static Entity resolveEntity(@Nullable Entity entity) {
        Entity current = entity;
        int depth = 0;
        while (current instanceof PartEntity<?> part && depth++ < 4) {
            Entity parent = part.getParent();
            if (parent == null || parent == current) break;
            current = parent;
        }
        return current;
    }

    /** Pure test-friendly predicate for {@code dragon_slayer} targets across both dragon mods. */
    public static boolean isDragonSlayerTarget(@Nullable ResourceLocation entityTypeId,
                                               boolean inSaintsDragonsTag,
                                               boolean iceAndFireActive,
                                               boolean saintsDragonsLoaded) {
        if (saintsDragonsLoaded && inSaintsDragonsTag) return true;
        if (entityTypeId == null) return false;
        String ns = entityTypeId.getNamespace();
        String path = entityTypeId.getPath().toLowerCase(Locale.ROOT);
        if (iceAndFireActive && ICE_AND_FIRE_MOD_ID.equals(ns)) return true;
        return saintsDragonsLoaded && SAINTS_DRAGONS_MOD_ID.equals(ns)
                && (SAINTS_DRAGON_PATHS.contains(path) || path.contains("dragon"));
    }

    /** Pure test-friendly predicate for {@code mythic_fortitude} dragon elemental/ability damage. */
    public static boolean isMythicFortitudeDamage(@Nullable ResourceLocation damageTypeId,
                                                  boolean elementalDamage,
                                                  boolean sourceIsSaintsDragon,
                                                  boolean iceAndFireActive,
                                                  boolean saintsDragonsLoaded) {
        if (damageTypeId != null) {
            String key = damageTypeId.toString();
            if (iceAndFireActive && ICE_AND_FIRE_DRAGON_DAMAGE.contains(key)) return true;
            if (saintsDragonsLoaded && SAINTS_DRAGON_DAMAGE.contains(key)) return true;
        }
        return saintsDragonsLoaded && sourceIsSaintsDragon && elementalDamage;
    }

    /** Pure test-friendly predicate for {@code dragon_breath_shield} across vanilla, IAF, and Saint's Dragons. */
    public static boolean isDragonBreathDamage(@Nullable ResourceLocation damageTypeId,
                                               boolean isVanillaBreath,
                                               boolean isNonMeleeAttack,
                                               boolean isEnderDragon,
                                               @Nullable ResourceLocation attackerTypeId,
                                               boolean attackerInSaintsDragonsTag) {
        if (isVanillaBreath) return true;
        if (damageTypeId != null) {
            String key = damageTypeId.toString();
            if (ICE_AND_FIRE_DRAGON_DAMAGE.contains(key)
                    || "saintsdragons:raevyx_lightning".equals(key)
                    || "saintsdragons:dragon_lightning_followup".equals(key)) {
                return true;
            }
        }
        if (!isNonMeleeAttack) return false;
        if (isEnderDragon || attackerInSaintsDragonsTag) return true;
        if (attackerTypeId == null) return false;
        String path = attackerTypeId.getPath().toLowerCase(Locale.ROOT);
        if (path.contains("dragon")) return true;
        return SAINTS_DRAGONS_MOD_ID.equals(attackerTypeId.getNamespace()) && SAINTS_DRAGON_PATHS.contains(path);
    }

    /** Pure test-friendly predicate for {@code draconic_fury} dragon weapons across both dragon mods. */
    public static boolean isDraconicWeaponId(@Nullable ResourceLocation itemId,
                                             boolean isMeleeWeaponClass,
                                             boolean isTieredItem,
                                             boolean iceAndFireActive,
                                             boolean saintsDragonsLoaded) {
        if (itemId == null) return false;
        String ns = itemId.getNamespace();
        String p = itemId.getPath().toLowerCase(Locale.ROOT);
        if (saintsDragonsLoaded && SAINTS_DRAGONS_MOD_ID.equals(ns)) {
            if (isMeleeWeaponClass) return true;
            if (!isTieredItem) return false;
            return p.contains("fang") || p.contains("claw") || p.contains("blade")
                    || p.contains("spear") || p.contains("halberd") || p.contains("dragon");
        }
        if (iceAndFireActive && (ICE_AND_FIRE_MOD_ID.equals(ns) || EPIC_KNIGHTS_IAF_MOD_ID.equals(ns))) {
            boolean dragonMaterial = p.contains("dragonbone") || p.contains("dragonsteel") || p.startsWith("dragon_");
            if (!dragonMaterial) return false;
            if (p.contains("helmet") || p.contains("chestplate") || p.contains("leggings")
                    || p.contains("boots") || p.contains("armor") || p.contains("pickaxe")
                    || p.contains("shovel") || p.contains("hoe") || p.contains("egg")
                    || p.contains("shield") || p.contains("template") || p.contains("ingot")
                    || p.contains("block") || p.contains("scale") || p.contains("bone_wall")
                    || p.contains("arrow") || p.contains("horn") || p.contains("flute")) {
                return false;
            }
            return isMeleeWeaponClass || isTieredItem
                    || p.contains("sword") || p.contains("bow") || p.contains("pike")
                    || p.contains("halberd") || p.contains("spear") || p.contains("lance")
                    || p.contains("glaive") || p.contains("dagger") || p.contains("mace")
                    || p.contains("hammer") || p.contains("axe");
        }
        return false;
    }

    /** Pure test-friendly predicate for {@code dragon_heart} consumables across both dragon mods. */
    public static boolean isDragonHeartFood(@Nullable ResourceLocation itemId) {
        if (itemId == null) return false;
        String p = itemId.getPath().toLowerCase(Locale.ROOT);
        if (p.contains("dragon")) return true;
        return SAINTS_DRAGONS_MOD_ID.equals(itemId.getNamespace()) && p.contains("heart");
    }

    /** Pure test-friendly predicate for {@code dragon_lore} hatchling entities across both mods. */
    public static boolean isDragonHatchlingType(@Nullable ResourceLocation entityTypeId,
                                                boolean inSaintsDragonsTag,
                                                boolean iceAndFireActive,
                                                boolean saintsDragonsLoaded) {
        if (saintsDragonsLoaded && inSaintsDragonsTag) return true;
        if (entityTypeId == null) return false;
        String ns = entityTypeId.getNamespace();
        String path = entityTypeId.getPath().toLowerCase(Locale.ROOT);
        if (iceAndFireActive && ICE_AND_FIRE_MOD_ID.equals(ns) && path.contains("dragon")) return true;
        return saintsDragonsLoaded && SAINTS_DRAGONS_MOD_ID.equals(ns)
                && (SAINTS_DRAGON_PATHS.contains(path) || path.contains("dragon"));
    }

    /** Live helper for {@code PerkEffectsHandler} ({@code dragon_breath_shield}). */
    public static boolean isDragonBreath(DamageSource source) {
        ResourceLocation damageType = damageTypeId(source);
        boolean nonMelee = !source.is(DamageTypes.MOB_ATTACK)
                && !source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
                && !source.is(DamageTypes.THORNS);
        Entity attacker = resolveEntity(source.getEntity());
        if (attacker == null) attacker = resolveEntity(source.getDirectEntity());
        ResourceLocation attackerId = attacker == null ? null : BuiltInRegistries.ENTITY_TYPE.getKey(attacker.getType());
        boolean inTag = attacker != null && attacker.getType().is(saintsDragonsTag());
        return isDragonBreathDamage(damageType, source.is(DamageTypes.DRAGON_BREATH), nonMelee,
                attacker instanceof EnderDragon, attackerId, inTag);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLivingHurt(RunicHurtEvent event) {
        boolean iafActive = IceAndFireIntegration.isActive();
        boolean saintsLoaded = SaintsDragonsIntegration.isModLoaded();
        if (!iafActive && !saintsLoaded) return;

        // Attacker-side harmonized dragon perks: Dragon Slayer & Draconic Fury.
        Entity sourceEntity = resolveEntity(event.getSource().getEntity());
        if (sourceEntity instanceof Player player && !player.isCreative() && !(player instanceof FakePlayer)) {
            Entity target = resolveEntity(event.getEntity());
            if (target != null) {
                ResourceLocation targetId = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
                boolean inTag = target.getType().is(saintsDragonsTag());
                if (isDragonSlayerTarget(targetId, inTag, iafActive, saintsLoaded)
                        && RegistryPerks.DRAGON_SLAYER != null
                        && RegistryPerks.DRAGON_SLAYER.get().isEnabled(player)) {
                    float bonus = HandlerCommonConfig.HANDLER.instance().dragonSlayerPercent / 100.0f;
                    event.setAmount(DamageMath.safeAmount(event.getAmount(), event.getAmount() * (1.0f + bonus)));
                }
            }

            if (RegistryPerks.DRACONIC_FURY != null && RegistryPerks.DRACONIC_FURY.get().isEnabled(player)) {
                ItemStack main = player.getMainHandItem();
                if (!main.isEmpty() && isDraconicWeapon(main, iafActive, saintsLoaded)) {
                    double pct = RegistryPerks.DRACONIC_FURY.get().getActiveValue(player)[0];
                    float dmg = event.getAmount();
                    event.setAmount(DamageMath.safeAmount(event.getAmount(), dmg + dmg * (float) (pct / 100.0)));
                    LivingEntity livingTarget = event.getEntity();
                    if (livingTarget != null) {
                        int seconds = Math.max(2, 2 + (int) (pct / 25.0));
                        livingTarget.igniteForSeconds(seconds);
                    }
                }
            }
        }

        // Defender-side harmonized dragon perk: Mythic Fortitude.
        if (event.getEntity() instanceof Player player && !player.isCreative() && !(player instanceof FakePlayer)) {
            DamageSource damageSource = event.getSource();
            ResourceLocation damageType = damageTypeId(damageSource);
            boolean elemental = damageSource.is(DamageTypeTags.IS_FIRE)
                    || damageSource.is(DamageTypeTags.IS_LIGHTNING)
                    || damageSource.is(DamageTypeTags.IS_FREEZING)
                    || damageSource.is(DamageTypes.DRAGON_BREATH)
                    || damageSource.is(DamageTypes.MAGIC)
                    || damageSource.is(DamageTypes.INDIRECT_MAGIC);
            Entity attacker = resolveEntity(damageSource.getEntity());
            if (attacker == null) attacker = resolveEntity(damageSource.getDirectEntity());
            boolean fromSaintsDragon = isSaintsDragonEntity(attacker, saintsLoaded);

            if (isMythicFortitudeDamage(damageType, elemental, fromSaintsDragon, iafActive, saintsLoaded)
                    && RegistryPerks.MYTHIC_FORTITUDE != null
                    && RegistryPerks.MYTHIC_FORTITUDE.get().isEnabled(player)) {
                float reduction = HandlerCommonConfig.HANDLER.instance().mythicFortitudePercent / 100.0f;
                event.setAmount(DamageMath.safeAmount(event.getAmount(), event.getAmount() * (1.0f - reduction)));
            }
        }
    }

    /** Harmonized hatchling-taming support for Beast Tamer and Dragon Lore across both dragon mods. */
    @SubscribeEvent
    public void onTameAttempt(PlayerInteractEvent.EntityInteract event) {
        boolean iafActive = IceAndFireIntegration.isActive();
        boolean saintsLoaded = SaintsDragonsIntegration.isModLoaded();
        if (!iafActive && !saintsLoaded) return;

        Player player = event.getEntity();
        if (player.level().isClientSide() || player.isCreative() || player instanceof FakePlayer) return;
        if (event.getItemStack().isEmpty()) return;

        Entity resolved = resolveEntity(event.getTarget());
        if (!(resolved instanceof TamableAnimal creature)) return;
        if (creature.isTame() || !creature.isBaby()) return;

        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(creature.getType());
        boolean inSaintsTag = creature.getType().is(saintsDragonsTag());
        boolean mythicalTarget = isDragonSlayerTarget(type, inSaintsTag, iafActive, saintsLoaded);
        if (!mythicalTarget) return;

        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        double chance = 0.0;
        if (RegistryPerks.BEAST_TAMER != null && RegistryPerks.BEAST_TAMER.get().isEnabled(player)
                && config.beastTamerProbability > 0) {
            chance += 1.0 / config.beastTamerProbability;
        }
        if (RegistryPerks.DRAGON_LORE != null && RegistryPerks.DRAGON_LORE.get().isEnabled(player)
                && isDragonHatchlingType(type, inSaintsTag, iafActive, saintsLoaded)) {
            chance += config.dragonLorePercent / 100.0;
        }
        if (chance <= 0 || player.getRandom().nextDouble() >= Math.min(1.0, chance)) return;

        creature.tame(player);
    }

    private static boolean isDraconicWeapon(ItemStack stack, boolean iafActive, boolean saintsLoaded) {
        Item item = stack.getItem();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        boolean meleeWeapon = item instanceof SwordItem || item instanceof AxeItem || item instanceof TridentItem;
        return isDraconicWeaponId(id, meleeWeapon, item instanceof TieredItem, iafActive, saintsLoaded);
    }

    private static boolean isSaintsDragonEntity(@Nullable Entity entity, boolean saintsLoaded) {
        if (!saintsLoaded || entity == null) return false;
        if (entity.getType().is(saintsDragonsTag())) return true;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return id != null && SAINTS_DRAGONS_MOD_ID.equals(id.getNamespace())
                && (SAINTS_DRAGON_PATHS.contains(id.getPath().toLowerCase(Locale.ROOT))
                        || id.getPath().toLowerCase(Locale.ROOT).contains("dragon"));
    }

    @Nullable
    private static ResourceLocation damageTypeId(DamageSource source) {
        return source.typeHolder().unwrapKey().map(key -> key.location()).orElse(null);
    }
}
