package com.otectus.runicskills.registry;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.common.util.DisabledContentMatcher;
import com.otectus.runicskills.common.util.LogOnce;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.handler.HandlerResources;
import com.otectus.runicskills.integration.ApothicPassiveHelper;
import com.otectus.runicskills.integration.ArsNouveauPassiveHelper;
import com.otectus.runicskills.integration.IronsSpellsPassiveHelper;
import com.otectus.runicskills.integration.ParCoolPresence;
import com.otectus.runicskills.integration.ParCoolSkillTreeModel;
import com.otectus.runicskills.integration.parcool.ParCoolPassiveHelper;
import com.otectus.runicskills.registry.availability.Availability;
import com.otectus.runicskills.registry.availability.Integration;
import com.otectus.runicskills.registry.skill.Skill;
import com.otectus.runicskills.registry.passive.Passive;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.RegistryBuilder;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static com.otectus.runicskills.registry.availability.Integration.*;


public class RegistryPassives {
    public static final ResourceKey<Registry<Passive>> PASSIVES_KEY = ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, "passives"));
    public static final DeferredRegister<Passive> PASSIVES = DeferredRegister.create(PASSIVES_KEY, RunicSkills.MOD_ID);
    // disableSync(): contents are config-derived and must not join the login handshake.
    // See RegistryPerks for the full rationale (RS-015).
    public static final Registry<Passive> PASSIVES_REGISTRY = PASSIVES.makeRegistry(builder -> builder.sync(false));

    /** See {@code RegistryPerks.REBUILDERS} — same reason, same mechanism. */
    private static final java.util.Map<String, Supplier<Passive>> REBUILDERS =
            new java.util.concurrent.ConcurrentHashMap<>();
    // Declared BEFORE the registration fields below, deliberately: static initialisers run in
    // textual order, so a map declared after them is still null when the first one calls
    // registerPassive() — which takes mod construction down with a NullPointerException.

    public static final DeferredHolder<Passive, Passive> ATTACK_DAMAGE = registerPassive("attack_damage", () -> register("attack_damage", RegistrySkills.STRENGTH::get, HandlerResources.create("textures/skill/strength/passive_attack_damage.png"), Attributes.ATTACK_DAMAGE, "96a891fe-5919-418d-8205-f50464391500", HandlerCommonConfig.HANDLER.instance().attackDamageValue, HandlerCommonConfig.HANDLER.instance().attackPassiveLevels));

    public static final DeferredHolder<Passive, Passive> ATTACK_KNOCKBACK = registerPassive("attack_knockback", () -> register("attack_knockback", RegistrySkills.STRENGTH::get, HandlerResources.create("textures/skill/strength/passive_attack_knockback.png"), Attributes.ATTACK_KNOCKBACK, "96a891fe-5919-418d-8205-f50464391501", HandlerCommonConfig.HANDLER.instance().attackKnockbackValue, HandlerCommonConfig.HANDLER.instance().attackKnockbackPassiveLevels));

    public static final DeferredHolder<Passive, Passive> MAX_HEALTH = registerPassive("max_health", () -> register("max_health", RegistrySkills.CONSTITUTION::get, HandlerResources.create("textures/skill/constitution/passive_max_health.png"), Attributes.MAX_HEALTH, "96a891fe-5919-418d-8205-f50464391502", HandlerCommonConfig.HANDLER.instance().maxHealthValue, HandlerCommonConfig.HANDLER.instance().maxHealthPassiveLevels));

    public static final DeferredHolder<Passive, Passive> KNOCKBACK_RESISTANCE = registerPassive("knockback_resistance", () -> register("knockback_resistance", RegistrySkills.CONSTITUTION::get, HandlerResources.create("textures/skill/constitution/passive_knockback_resistance.png"), Attributes.KNOCKBACK_RESISTANCE, "96a891fe-5919-418d-8205-f50464391503", HandlerCommonConfig.HANDLER.instance().knockbackResistanceValue, HandlerCommonConfig.HANDLER.instance().knockbackResistancePassiveLevels));

    public static final DeferredHolder<Passive, Passive> MOVEMENT_SPEED = registerPassive("movement_speed", () -> register("movement_speed", RegistrySkills.DEXTERITY::get, HandlerResources.create("textures/skill/dexterity/passive_movement_speed.png"), Attributes.MOVEMENT_SPEED, "96a891fe-5919-418d-8205-f50464391504", HandlerCommonConfig.HANDLER.instance().movementSpeedValue, HandlerCommonConfig.HANDLER.instance().movementSpeedPassiveLevels));

    public static final DeferredHolder<Passive, Passive> PROJECTILE_DAMAGE = registerPassive("projectile_damage", () -> register("projectile_damage", RegistrySkills.DEXTERITY::get, HandlerResources.create("textures/skill/dexterity/passive_projectile_damage.png"), RegistryAttributes.getEffectiveProjectileDamage(), "96a891fe-5919-418d-8205-f50464391505", HandlerCommonConfig.HANDLER.instance().projectileDamageValue, HandlerCommonConfig.HANDLER.instance().projectileDamagePassiveLevels));

    public static final DeferredHolder<Passive, Passive> ARMOR = registerPassive("armor", () -> register("armor", RegistrySkills.ENDURANCE::get, HandlerResources.create("textures/skill/endurance/passive_armor.png"), Attributes.ARMOR, "96a891fe-5919-418d-8205-f50464391506", HandlerCommonConfig.HANDLER.instance().armorValue, HandlerCommonConfig.HANDLER.instance().armorPassiveLevels));

    public static final DeferredHolder<Passive, Passive> ARMOR_TOUGHNESS = registerPassive("armor_toughness", () -> register("armor_toughness", RegistrySkills.ENDURANCE::get, HandlerResources.create("textures/skill/endurance/passive_armor_toughness.png"), Attributes.ARMOR_TOUGHNESS, "96a891fe-5919-418d-8205-f50464391507", HandlerCommonConfig.HANDLER.instance().armorToughnessValue, HandlerCommonConfig.HANDLER.instance().armorToughnessPassiveLevels));

    public static final DeferredHolder<Passive, Passive> ATTACK_SPEED = registerPassive("attack_speed", () -> register("attack_speed", RegistrySkills.INTELLIGENCE::get, HandlerResources.create("textures/skill/intelligence/passive_attack_speed.png"), Attributes.ATTACK_SPEED, "96a891fe-5919-418d-8205-f50464391508", HandlerCommonConfig.HANDLER.instance().attackSpeedValue, HandlerCommonConfig.HANDLER.instance().attackSpeedPassiveLevels));

    public static final DeferredHolder<Passive, Passive> ENTITY_REACH = registerPassive("entity_reach", () -> register("entity_reach", RegistrySkills.INTELLIGENCE::get, HandlerResources.create("textures/skill/intelligence/passive_entity_reach.png"), Attributes.ENTITY_INTERACTION_RANGE, "96a891fe-5919-418d-8205-f50464391509", HandlerCommonConfig.HANDLER.instance().entityReachValue, HandlerCommonConfig.HANDLER.instance().entityReachPassiveLevels));

    // Building passives
    public static final DeferredHolder<Passive, Passive> BLOCK_REACH = registerPassive("block_reach", () -> register("block_reach", RegistrySkills.BUILDING::get, HandlerResources.create("textures/skill/building/passive_block_reach.png"), Attributes.BLOCK_INTERACTION_RANGE, "96a891fe-5919-418d-8205-f50464391510", HandlerCommonConfig.HANDLER.instance().blockReachValue, HandlerCommonConfig.HANDLER.instance().blockReachPassiveLevels));

    public static final DeferredHolder<Passive, Passive> BREAK_SPEED = registerPassive("break_speed", () -> register("break_speed", RegistrySkills.BUILDING::get, HandlerResources.create("textures/skill/building/passive_break_speed.png"), RegistryAttributes.getEffectiveBreakSpeed(), "96a891fe-5919-418d-8205-f50464391511", HandlerCommonConfig.HANDLER.instance().breakSpeedValue, HandlerCommonConfig.HANDLER.instance().breakSpeedPassiveLevels));

    // Wisdom base passives
    public static final DeferredHolder<Passive, Passive> ENCHANTING_POWER = registerPassive("enchanting_power", () -> register("enchanting_power", RegistrySkills.WISDOM::get, HandlerResources.create("textures/skill/wisdom/passive_enchanting_power.png"), RegistryAttributes.ENCHANTING_POWER, "96a891fe-5919-418d-8205-f50464391540", HandlerCommonConfig.HANDLER.instance().enchantingPowerValue, HandlerCommonConfig.HANDLER.instance().enchantingPowerPassiveLevels));

    public static final DeferredHolder<Passive, Passive> XP_BONUS = registerPassive("xp_bonus", () -> register("xp_bonus", RegistrySkills.WISDOM::get, HandlerResources.create("textures/skill/wisdom/passive_xp_bonus.png"), RegistryAttributes.XP_BONUS, "96a891fe-5919-418d-8205-f50464391541", HandlerCommonConfig.HANDLER.instance().xpBonusValue, HandlerCommonConfig.HANDLER.instance().xpBonusPassiveLevels));

    public static final DeferredHolder<Passive, Passive> BENEFICIAL_EFFECT = registerPassive("beneficial_effect", () -> register("beneficial_effect", RegistrySkills.MAGIC::get, HandlerResources.create("textures/skill/magic/passive_beneficial_effect.png"), RegistryAttributes.BENEFICIAL_EFFECT, "96a891fe-5919-418d-8205-f50464391512", HandlerCommonConfig.HANDLER.instance().beneficialEffectValue, HandlerCommonConfig.HANDLER.instance().beneficialEffectPassiveLevels));

    public static final DeferredHolder<Passive, Passive> MAGIC_RESIST = registerPassive("magic_resist", () -> register("magic_resist", RegistrySkills.MAGIC::get, HandlerResources.create("textures/skill/magic/passive_magic_resist.png"), RegistryAttributes.MAGIC_RESIST, "96a891fe-5919-418d-8205-f50464391513", HandlerCommonConfig.HANDLER.instance().magicResistValue, HandlerCommonConfig.HANDLER.instance().magicResistPassiveLevels));

    public static final DeferredHolder<Passive, Passive> CRITICAL_DAMAGE = registerPassive("critical_damage", () -> register("critical_damage", RegistrySkills.FORTUNE::get, HandlerResources.create("textures/skill/fortune/passive_critical_damage.png"), RegistryAttributes.getEffectiveCritDamage(), "96a891fe-5919-418d-8205-f50464391515", HandlerCommonConfig.HANDLER.instance().criticalDamageValue, HandlerCommonConfig.HANDLER.instance().criticalDamagePassiveLevels));

    public static final DeferredHolder<Passive, Passive> FORTUNE = registerPassive("fortune", () -> register("fortune", RegistrySkills.FORTUNE::get, HandlerResources.create("textures/skill/fortune/passive_luck.png"), Attributes.LUCK, "96a891fe-5919-418d-8205-f50464391514", HandlerCommonConfig.HANDLER.instance().luckValue, HandlerCommonConfig.HANDLER.instance().luckPassiveLevels));

    // Iron's Spells 'n Spellbooks Integration passives
    public static final DeferredHolder<Passive, Passive> SPELL_POWER = integrated(IRONS_SPELLBOOKS, "spell_power", RegistrySkills.MAGIC::get, "textures/skill/magic/passive_spell_power.png",
            "96a891fe-5919-418d-8205-f50464391520", () -> IronsSpellsPassiveHelper.getSpellPower(), config -> config.ironsSpellPowerValue, config -> config.ironsSpellPowerPassiveLevels);
    public static final DeferredHolder<Passive, Passive> MAX_MANA = integrated(IRONS_SPELLBOOKS, "max_mana", RegistrySkills.INTELLIGENCE::get, "textures/skill/intelligence/passive_max_mana.png",
            "96a891fe-5919-418d-8205-f50464391521", () -> IronsSpellsPassiveHelper.getMaxMana(), config -> config.ironsMaxManaValue, config -> config.ironsMaxManaPassiveLevels);
    public static final DeferredHolder<Passive, Passive> CAST_TIME_REDUCTION = integrated(IRONS_SPELLBOOKS, "cast_time_reduction", RegistrySkills.WISDOM::get, "textures/skill/wisdom/passive_cast_time_reduction.png",
            "96a891fe-5919-418d-8205-f50464391522", () -> IronsSpellsPassiveHelper.getCastTimeReduction(), config -> config.ironsCastTimeReductionValue, config -> config.ironsCastTimeReductionPassiveLevels);

    // Ars Nouveau Integration passives
    public static final DeferredHolder<Passive, Passive> ARS_SPELL_DAMAGE = integrated(ARS_NOUVEAU, "ars_spell_damage", RegistrySkills.MAGIC::get, "textures/skill/magic/passive_ars_spell_damage.png",
            "96a891fe-5919-418d-8205-f50464391530", () -> ArsNouveauPassiveHelper.getArsSpellDamage(), config -> config.arsSpellDamageBonusValue, config -> config.arsSpellDamageBonusPassiveLevels);
    public static final DeferredHolder<Passive, Passive> ARS_FLAT_MANA = integrated(ARS_NOUVEAU, "ars_flat_mana", RegistrySkills.INTELLIGENCE::get, "textures/skill/intelligence/passive_ars_mana.png",
            "96a891fe-5919-418d-8205-f50464391531", () -> ArsNouveauPassiveHelper.getArsFlatMana(), config -> config.arsFlatManaBonusValue, config -> config.arsFlatManaBonusPassiveLevels);
    public static final DeferredHolder<Passive, Passive> ARS_WARDING = integrated(ARS_NOUVEAU, "ars_warding", RegistrySkills.ENDURANCE::get, "textures/skill/endurance/passive_ars_warding.png",
            "96a891fe-5919-418d-8205-f50464391532", () -> ArsNouveauPassiveHelper.getArsWarding(), config -> config.arsWardingValue, config -> config.arsWardingPassiveLevels);

    // Apothic Attributes Integration passives
    public static final DeferredHolder<Passive, Passive> APOTHIC_LIFE_STEAL = integrated(APOTHIC_ATTRIBUTES, "life_steal", RegistrySkills.STRENGTH::get, "textures/skill/strength/passive_life_steal.png",
            "96a891fe-5919-418d-8205-f50464391530", () -> ApothicPassiveHelper.getLifeSteal(), config -> config.apothicLifeStealValue, config -> config.apothicLifeStealPassiveLevels);
    public static final DeferredHolder<Passive, Passive> APOTHIC_HEALING_RECEIVED = integrated(APOTHIC_ATTRIBUTES, "healing_received", RegistrySkills.CONSTITUTION::get, "textures/skill/constitution/passive_healing_received.png",
            "96a891fe-5919-418d-8205-f50464391531", () -> ApothicPassiveHelper.getHealingReceived(), config -> config.apothicHealingReceivedValue, config -> config.apothicHealingReceivedPassiveLevels);
    public static final DeferredHolder<Passive, Passive> APOTHIC_DRAW_SPEED = integrated(APOTHIC_ATTRIBUTES, "draw_speed", RegistrySkills.DEXTERITY::get, "textures/skill/dexterity/passive_draw_speed.png",
            "96a891fe-5919-418d-8205-f50464391532", () -> ApothicPassiveHelper.getDrawSpeed(), config -> config.apothicDrawSpeedValue, config -> config.apothicDrawSpeedPassiveLevels);
    public static final DeferredHolder<Passive, Passive> APOTHIC_DODGE_CHANCE = integrated(APOTHIC_ATTRIBUTES, "dodge_chance", RegistrySkills.ENDURANCE::get, "textures/skill/endurance/passive_dodge_chance.png",
            "96a891fe-5919-418d-8205-f50464391533", () -> ApothicPassiveHelper.getDodgeChance(), config -> config.apothicDodgeChanceValue, config -> config.apothicDodgeChancePassiveLevels);
    public static final DeferredHolder<Passive, Passive> APOTHIC_EXPERIENCE_GAINED = integrated(APOTHIC_ATTRIBUTES, "experience_gained", RegistrySkills.INTELLIGENCE::get, "textures/skill/intelligence/passive_experience_gained.png",
            "96a891fe-5919-418d-8205-f50464391534", () -> ApothicPassiveHelper.getExperienceGained(), config -> config.apothicExperienceGainedValue, config -> config.apothicExperienceGainedPassiveLevels);
    public static final DeferredHolder<Passive, Passive> APOTHIC_MINING_SPEED = integrated(APOTHIC_ATTRIBUTES, "mining_speed", RegistrySkills.BUILDING::get, "textures/skill/building/passive_mining_speed.png",
            "96a891fe-5919-418d-8205-f50464391535", () -> ApothicPassiveHelper.getMiningSpeed(), config -> config.apothicMiningSpeedValue, config -> config.apothicMiningSpeedPassiveLevels);
    public static final DeferredHolder<Passive, Passive> APOTHIC_COLD_DAMAGE = integrated(APOTHIC_ATTRIBUTES, "cold_damage", RegistrySkills.MAGIC::get, "textures/skill/magic/passive_cold_damage.png",
            "96a891fe-5919-418d-8205-f50464391536", () -> ApothicPassiveHelper.getColdDamage(), config -> config.apothicColdDamageValue, config -> config.apothicColdDamagePassiveLevels);
    public static final DeferredHolder<Passive, Passive> APOTHIC_CRIT_CHANCE = integrated(APOTHIC_ATTRIBUTES, "crit_chance", RegistrySkills.FORTUNE::get, "textures/skill/fortune/passive_crit_chance.png",
            "96a891fe-5919-418d-8205-f50464391537", () -> ApothicPassiveHelper.getCritChance(), config -> config.apothicCritChanceValue, config -> config.apothicCritChancePassiveLevels);
    public static final DeferredHolder<Passive, Passive> APOTHIC_FIRE_DAMAGE = integrated(APOTHIC_ATTRIBUTES, "fire_damage", RegistrySkills.MAGIC::get, "textures/skill/magic/passive_fire_damage.png",
            "96a891fe-5919-418d-8205-f50464391550", () -> ApothicPassiveHelper.getFireDamage(), config -> config.apothicFireDamageValue, config -> config.apothicFireDamagePassiveLevels);
    public static final DeferredHolder<Passive, Passive> APOTHIC_ARROW_VELOCITY = integrated(APOTHIC_ATTRIBUTES, "arrow_velocity", RegistrySkills.DEXTERITY::get, "textures/skill/dexterity/passive_arrow_velocity.png",
            "96a891fe-5919-418d-8205-f50464391551", () -> ApothicPassiveHelper.getArrowVelocity(), config -> config.apothicArrowVelocityValue, config -> config.apothicArrowVelocityPassiveLevels);
    public static final DeferredHolder<Passive, Passive> APOTHIC_ARMOR_PIERCE = integrated(APOTHIC_ATTRIBUTES, "armor_pierce", RegistrySkills.STRENGTH::get, "textures/skill/strength/passive_armor_pierce.png",
            "96a891fe-5919-418d-8205-f50464391552", () -> ApothicPassiveHelper.getArmorPierce(), config -> config.apothicArmorPierceValue, config -> config.apothicArmorPiercePassiveLevels);

    // Forge native attributes
    public static final DeferredHolder<Passive, Passive> SWIM_SPEED = registerPassive("swim_speed", () -> register("swim_speed", RegistrySkills.CONSTITUTION::get, HandlerResources.create("textures/skill/constitution/passive_swim_speed.png"), NeoForgeMod.SWIM_SPEED, "96a891fe-5919-418d-8205-f50464391553", HandlerCommonConfig.HANDLER.instance().swimSpeedValue, HandlerCommonConfig.HANDLER.instance().swimSpeedPassiveLevels));

    // Tinkering skill passives
    public static final DeferredHolder<Passive, Passive> REPAIR_EFFICIENCY = registerPassive("repair_efficiency", () -> register("repair_efficiency", RegistrySkills.TINKERING::get, HandlerResources.create("textures/skill/tinkering/passive_repair_efficiency.png"), RegistryAttributes.REPAIR_EFFICIENCY, "96a891fe-5919-418d-8205-f50464391560", HandlerCommonConfig.HANDLER.instance().repairEfficiencyValue, HandlerCommonConfig.HANDLER.instance().repairEfficiencyPassiveLevels));
    public static final DeferredHolder<Passive, Passive> CRAFTING_LUCK = registerPassive("crafting_luck", () -> register("crafting_luck", RegistrySkills.TINKERING::get, HandlerResources.create("textures/skill/tinkering/passive_crafting_luck.png"), RegistryAttributes.CRAFTING_LUCK, "96a891fe-5919-418d-8205-f50464391561", HandlerCommonConfig.HANDLER.instance().craftingLuckValue, HandlerCommonConfig.HANDLER.instance().craftingLuckPassiveLevels));

    // ParCool! 3.4.3.3-NF & 4.0.2.0 Integration passives
    public static final DeferredHolder<Passive, Passive> PARCOOL_MAX_STAMINA = integrated(PARCOOL, "parcool_max_stamina", RegistrySkills.ENDURANCE::get, "textures/skill/endurance/passive_parcool_max_stamina.png",
            "96a891fe-5919-418d-8205-f50464391562", () -> ParCoolPassiveHelper.getMaxStamina(), config -> config.parcoolMaxStaminaValue, config -> config.parcoolMaxStaminaPassiveLevels);
    public static final DeferredHolder<Passive, Passive> PARCOOL_STAMINA_RECOVERY = integrated(PARCOOL, "parcool_stamina_recovery", RegistrySkills.CONSTITUTION::get, "textures/skill/constitution/passive_parcool_stamina_recovery.png",
            "96a891fe-5919-418d-8205-f50464391563", () -> ParCoolPassiveHelper.getStaminaRecovery(), config -> config.parcoolStaminaRecoveryValue, config -> config.parcoolStaminaRecoveryPassiveLevels);
    public static final DeferredHolder<Passive, Passive> PARCOOL_FAST_RUN_SPEED = integrated(PARCOOL, "parcool_fast_run_speed", RegistrySkills.DEXTERITY::get, "textures/skill/dexterity/passive_parcool_fast_run_speed.png",
            "96a891fe-5919-418d-8205-f50464391564", () -> ParCoolPassiveHelper.getFastRunSpeed(), config -> config.parcoolFastRunSpeedValue, config -> config.parcoolFastRunSpeedPassiveLevels);

    private static Passive register(String name, Supplier<Skill> skillSupplier, ResourceLocation texture, Holder<Attribute> attribute, String attributeUuid, Object attributeValue, int... levelsRequired) {
        ResourceLocation key = ResourceLocation.fromNamespaceAndPath(RunicSkills.MOD_ID, name);
        return new Passive(key, skillSupplier, texture, attribute, attributeUuid, attributeValue, levelsRequired);
    }


    /**
     * A passive whose attribute belongs to another mod. It is registered on every install, so its id
     * and its saved level keep resolving; without the mod it has no attribute and {@link Availability}
     * reports why. The attribute is only asked for when the mod is there to answer.
     */
    private static DeferredHolder<Passive, Passive> integrated(Integration integration, String name, Supplier<Skill> skill,
                                                      String texture, String attributeUuid, Supplier<Holder<Attribute>> attribute,
                                                      Function<HandlerCommonConfig, Object> value,
                                                      Function<HandlerCommonConfig, int[]> levels) {
        return registerPassive(name, () -> {
            HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
            return register(name, skill, HandlerResources.create(texture), attributeOf(integration, name, attribute),
                    attributeUuid, value.apply(config), levels.apply(config));
        });
    }

    @org.jetbrains.annotations.Nullable
    private static Holder<Attribute> attributeOf(Integration integration, String name, Supplier<Holder<Attribute>> attribute) {
        if (!integration.loadable()) return null;
        try {
            Holder<Attribute> holder = attribute.get();
            if (holder.isBound()) return holder;
            LogOnce.warnOnce("passive-attribute-" + name,
                    "Passive " + name + " is unavailable: " + integration.displayName() + " did not register its attribute.");
            return null;
        } catch (RuntimeException | LinkageError e) {
            LogOnce.warnOnce("passive-attribute-" + name,
                    "Passive " + name + " is unavailable: " + integration.displayName() + " does not provide its attribute (" + e + ").");
            return null;
        }
    }

    /** Registers a passive and records how to rebuild it from the current configuration. */
    private static DeferredHolder<Passive, Passive> registerPassive(String path, Supplier<Passive> factory) {
        REBUILDERS.put(path, factory);
        return PASSIVES.register(path, factory);
    }

    /**
     * Re-reads every passive's per-level value and requirement array from the configuration in
     * force right now, so a reload changes the levels players can actually buy rather than only
     * the numbers the attribute pass happens to read live (RS10-005).
     *
     * @return how many passives were refreshed
     */
    public static int refreshFromConfig() {
        int refreshed = 0;
        for (Passive passive : getCachedValues()) {
            Supplier<Passive> factory = REBUILDERS.get(passive.getName());
            if (factory == null) continue;
            try {
                passive.adoptTunables(factory.get());
                refreshed++;
            } catch (RuntimeException e) {
                RunicSkills.getLOGGER().warn("Could not refresh passive {} from config: {}",
                        passive.getName(), e.toString());
            }
        }
        return refreshed;
    }

    public static void load(IEventBus eventBus) {
        PASSIVES.register(eventBus);
    }

    private static volatile List<Passive> cachedValues;
    private static volatile Map<String, Passive> cachedByName;

    public static List<Passive> getCachedValues() {
        if (cachedValues == null) {
            cachedValues = List.copyOf(PASSIVES_REGISTRY.stream().toList());
        }
        return cachedValues;
    }

    @org.jetbrains.annotations.Nullable
    public static Passive getPassive(String passiveName) {
        if (cachedByName == null) {
            cachedByName = getCachedValues().stream()
                    .collect(Collectors.toUnmodifiableMap(Passive::getName, Passive::get));
        }
        return cachedByName.get(passiveName);
    }

    // Disabled-via-config support. Accepts either a bare registry path ("attack_damage") or
    // a full id ("runicskills:attack_damage"); matches both against the disabledPassives list.
    public static boolean isDisabled(String passiveName) {
        return DisabledContentMatcher.matches(passiveName, RunicSkills.MOD_ID,
                HandlerCommonConfig.HANDLER.instance().disabledPassives);
    }

    private static boolean isParCoolStaminaPassiveHiddenOnClient(Passive passive) {
        return passive != null
                && RunicSkills.MOD_ID.equals(passive.getMod())
                && ParCoolSkillTreeModel.isParCoolStaminaPassive(passive.getName())
                && ParCoolPresence.isStaminaAttributesSupported()
                && !ParCoolPresence.usesParCoolStaminaForUi();
    }

    /** Whether the passive can do nothing here, for any reason: see {@link Availability}. */
    public static boolean isDisabled(Passive passive) {
        return passive != null && !Availability.of(passive).usable();
    }

    /** Whether the server's {@code disabledPassives} list names this passive. */
    public static boolean isListedDisabled(Passive passive) {
        List<String> disabled = HandlerCommonConfig.HANDLER.instance().disabledPassives;
        if (disabled == null || disabled.isEmpty()) return false;
        return isDisabled(passive.getName()) || isDisabled(passive.getMod() + ":" + passive.getName());
    }

    /**
     * Whether the skill tree leaves the passive out. A passive the server switched off follows
     * {@code hideDisabledPassives}; one that cannot work here is left out regardless, and so is a
     * ParCool stamina passive while the client uses another stamina system.
     */
    public static boolean isHiddenFromUi(Passive passive) {
        return isParCoolStaminaPassiveHiddenOnClient(passive)
                || Availability.of(passive).hidden(HandlerCommonConfig.HANDLER.instance().hideDisabledPassives);
    }

    /** As {@link #isHiddenFromUi(Passive)}, but never hides one this player has levels in. */
    public static boolean isHiddenFromUi(Passive passive, SkillCapability capability) {
        return isHiddenFromUi(passive) && (capability == null || capability.getPassiveLevel(passive) < 1);
    }
}
