package com.otectus.runicskills.integration.lock;

import com.otectus.runicskills.config.models.LockItem;
import net.minecraft.world.item.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Verified vanilla native material identities; unknown modded tiers keep the documented fallback.
 *
 * <p>A modded item whose material is not a vanilla enum can still carry vanilla material evidence
 * (2.4.1). Without it, the Epic Knights family's wooden swords, gambesons and wooden shields fell to
 * the namespace fallback and were gated like level-12 gear. A provider opts in per mod family after
 * that family's items were inspected ({@link Evidence}); the evidence is used only when it exists,
 * and it never makes an item more lenient than the vanilla item it matches:
 * <ul>
 *   <li>a tool tier whose level, uses, speed, damage bonus and enchantability equal a vanilla
 *       {@link Tiers} constant is that tier (Epic Knights' {@code ModItemTier.WOOD} copies
 *       {@code Tiers.WOOD} field for field); any other tier takes the vanilla tier whose repair
 *       material its repair ingredient accepts (Japanese Armory's tonfa is repaired with planks, its
 *       kunai and kama with iron ingots);</li>
 *   <li>an armour piece takes the lightest vanilla {@link ArmorMaterials} that it does not exceed in
 *       its own slot's defence, nor in toughness or knockback resistance;</li>
 *   <li>a shield with no tier takes the vanilla tier whose repair material repairs it (planks are
 *       wood, cobblestone stone, an iron ingot iron, ...); a steel or other modded repair material
 *       is not evidence;</li>
 *   <li>an untiered bow (not a crossbow) is wood tier when the provider declares it: the Epic Knights
 *       longbow is wooden rods, a hilt and string, with no tier or repair material.</li>
 * </ul>
 */
public final class NativeMaterialLocks {
    public enum Outcome { REQUIREMENTS, UNRESTRICTED, UNHANDLED, UNDETERMINED }
    public record Resolution(Outcome outcome, String evidence, Integer reference, LockItem rule) {}

    /**
     * Which modded-material evidence a provider accepts for its namespaces.
     *
     * @param moddedMaterials      equal tool tiers, dominated armour, shield repair materials
     * @param woodenBowNamespaces  namespaces whose untiered {@link BowItem}s were inspected and are wood tier
     */
    public record Evidence(boolean moddedMaterials, java.util.Set<String> woodenBowNamespaces) {
        public static final Evidence NONE = new Evidence(false, java.util.Set.of());

        public Evidence {
            woodenBowNamespaces = woodenBowNamespaces == null ? java.util.Set.of() : java.util.Set.copyOf(woodenBowNamespaces);
        }

        boolean woodenBow(String id) {
            int colon = id.indexOf(':');
            return colon > 0 && woodenBowNamespaces.contains(id.substring(0, colon));
        }
    }

    private NativeMaterialLocks() {}

    public static Resolution resolve(String id, Item item, int fallback, float multiplier) {
        return resolve(id, item, fallback, multiplier, Evidence.NONE);
    }

    public static Resolution resolve(String id, Item item, int fallback, float multiplier, Evidence accepted) {
        boolean modded = accepted != null && accepted.moddedMaterials();
        if (item == null || item instanceof BlockItem || item.isEdible()
                || (!(item instanceof TieredItem) && id.matches(".*_(head|blade|handle|part|blueprint|ingot|nugget|repair_kit)$")))
            return new Resolution(Outcome.UNHANDLED, "native non-equipment/component exclusion", null, null);
        Integer tier = null;
        String evidence = "unhandled non-equipment";
        if (item instanceof TieredItem tool && tool.getTier() instanceof Tiers nativeTier) {
            tier = level(nativeTier);
            evidence = "native vanilla tier: " + nativeTier.name();
        } else if (item instanceof ArmorItem armor && armor.getMaterial() instanceof ArmorMaterials material) {
            tier = level(material);
            evidence = "native vanilla armor material: " + material.name();
        } else if (modded && item instanceof TieredItem tool) {
            Tiers same = sameTier(tool.getTier());
            if (same != null) {
                tier = level(same);
                evidence = "modded tier equal to vanilla " + same.name();
            } else {
                Tiers repaired = repairTier(tool.getTier());
                if (repaired != null) {
                    tier = level(repaired);
                    evidence = "modded tier repaired with vanilla " + repaired.name() + " material";
                }
            }
        } else if (modded && item instanceof ArmorItem armor) {
            ArmorMaterials equivalent = equivalentArmor(armor);
            if (equivalent != null) {
                tier = level(equivalent);
                evidence = "modded armor no stronger than vanilla " + equivalent.name() + " in its slot";
            }
        } else if (modded && item instanceof ShieldItem) {
            Tiers repairTier = repairTier(item);
            if (repairTier != null) {
                tier = level(repairTier);
                evidence = "untiered shield repaired with vanilla " + repairTier.name() + " material";
            }
        } else if (accepted != null && accepted.woodenBow(id) && item instanceof BowItem) {
            tier = 0;
            evidence = "untiered wooden bow (inspected for this mod family)";
        }
        if (tier != null && tier == 0) return new Resolution(Outcome.UNRESTRICTED, evidence, 0, LockItem.unrestricted(id));
        LockItem generated = LockGen.gearLock(id, tier == null ? fallback : tier, multiplier);
        if (generated == null) return new Resolution(Outcome.UNHANDLED, evidence, null, null);
        if (tier == null) evidence = "namespace fallback; material not verified";
        return new Resolution(tier == null ? Outcome.UNDETERMINED : Outcome.REQUIREMENTS, evidence, tier, generated);
    }

    static int level(Tiers tier) {
        return switch (tier) { case WOOD -> 0; case STONE -> 2; case GOLD -> 6;
            case IRON -> 8; case DIAMOND -> 16; case NETHERITE -> 24; };
    }

    static int level(ArmorMaterials material) {
        return switch (material) { case LEATHER -> 0; case CHAIN -> 4; case GOLD -> 6; case IRON -> 8;
            case DIAMOND -> 16; case NETHERITE -> 24; case TURTLE -> 6; };
    }

    private static Tiers sameTier(Tier tier) {
        try {
            Map<Tiers, MaterialEquivalence.TierStats> refs = new LinkedHashMap<>();
            for (Tiers t : Tiers.values()) refs.put(t, stats(t));
            return MaterialEquivalence.sameTier(stats(tier), refs);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static MaterialEquivalence.TierStats stats(Tier tier) {
        return new MaterialEquivalence.TierStats(tier.getLevel(), tier.getUses(), tier.getSpeed(),
                tier.getAttackDamageBonus(), tier.getEnchantmentValue());
    }

    /** Lightest first by lock level; turtle (a helmet-only material) is never an equivalent. */
    private static final ArmorMaterials[] ARMOR_ORDER = {
            ArmorMaterials.LEATHER, ArmorMaterials.CHAIN, ArmorMaterials.GOLD, ArmorMaterials.IRON,
            ArmorMaterials.DIAMOND, ArmorMaterials.NETHERITE};

    private static ArmorMaterials equivalentArmor(ArmorItem armor) {
        try {
            ArmorItem.Type type = armor.getType();
            ArmorMaterial material = armor.getMaterial();
            Map<ArmorMaterials, MaterialEquivalence.ArmorStats> refs = new LinkedHashMap<>();
            for (ArmorMaterials m : ARMOR_ORDER) refs.put(m, armorStats(m, type));
            return MaterialEquivalence.lightestDominating(armorStats(material, type), refs);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static MaterialEquivalence.ArmorStats armorStats(ArmorMaterial material, ArmorItem.Type type) {
        return new MaterialEquivalence.ArmorStats(material.getDefenseForType(type), material.getToughness(),
                material.getKnockbackResistance());
    }

    /** Vanilla repair materials, one representative each, lightest tier first. */
    private static final Object[][] REPAIR_PROBES = {
            {Tiers.WOOD, Items.OAK_PLANKS}, {Tiers.STONE, Items.COBBLESTONE}, {Tiers.GOLD, Items.GOLD_INGOT},
            {Tiers.IRON, Items.IRON_INGOT}, {Tiers.DIAMOND, Items.DIAMOND}, {Tiers.NETHERITE, Items.NETHERITE_INGOT}};

    private static Tiers repairTier(Item item) {
        try {
            ItemStack self = new ItemStack(item);
            for (Object[] probe : REPAIR_PROBES) {
                if (item.isValidRepairItem(self, new ItemStack((Item) probe[1]))) return (Tiers) probe[0];
            }
        } catch (RuntimeException e) {
            return null;
        }
        return null;
    }

    private static Tiers repairTier(Tier tier) {
        try {
            var ingredient = tier.getRepairIngredient();
            if (ingredient == null || ingredient.isEmpty()) return null;
            for (Object[] probe : REPAIR_PROBES) {
                if (ingredient.test(new ItemStack((Item) probe[1]))) return (Tiers) probe[0];
            }
        } catch (RuntimeException e) {
            return null;
        }
        return null;
    }
}
