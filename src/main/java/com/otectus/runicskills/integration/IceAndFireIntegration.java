package com.otectus.runicskills.integration;

import com.otectus.runicskills.common.combat.DamageMath;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.config.models.LockItem;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.lock.LockGen;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistrySkills;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class IceAndFireIntegration {

    /**
     * Whether this integration should do anything right now: Ice and Fire is installed
     * <em>and</em> {@code enableIceAndFireIntegration} is on in the configuration in force.
     *
     * <p>The toggle used to be read once, in the mod constructor, to decide whether to register
     * this subscriber at all — so turning it off on a running server left the handlers registered
     * and firing, and turning it on could not register a subscriber that had been skipped
     * (RS10-011). The adapter is now registered whenever its upstream mod is present and every
     * entry point asks this instead, which makes the toggle work live in both directions.
     */
    public static boolean isActive() {
        return isModLoaded() && HandlerCommonConfig.HANDLER.instance().enableIceAndFireIntegration;
    }


    private static final String MOD_ID = "iceandfire";

    private static final Set<String> DRAGON_DAMAGE_TYPES = Set.of(
            "iceandfire:dragon_fire", "iceandfire:dragon_ice", "iceandfire:dragon_lightning"
    );

    public static boolean isModLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    // --- Dragon Colors ---

    private static final String[] DRAGON_COLORS = {
            "red", "blue", "white", "green", "bronze",
            "copper", "silver", "gray", "sapphire",
            "electric", "amythest"
    };

    // --- Dragon Elements ---

    private static final String[] ELEMENTS = {"fire", "ice", "lightning"};

    // --- Equipment Slots ---

    private static final String[] ARMOR_SLOTS = {"helmet", "chestplate", "leggings", "boots"};
    private static final String[] TOOL_TYPES = {"sword", "pickaxe", "axe", "shovel", "hoe"};
    private static final String[] DRAGON_ARMOR_SLOTS = {"head", "body", "neck", "tail"};

    // --- Myrmex Variants ---

    private static final String[] MYRMEX_BIOMES = {"desert", "jungle"};

    // --- Main Entry Point ---

    public static List<LockItem> generateLockItems() {
        if (!HandlerCommonConfig.HANDLER.instance().iceFireEnableLockItems) {
            return List.of();
        }

        float multiplier = HandlerCommonConfig.HANDLER.instance().iceFireLevelMultiplier;
        List<LockItem> items = new ArrayList<>();

        generateMyrmexItems(items, multiplier);
        generateDragonBoneWeapons(items, multiplier);
        generateDragonsteelItems(items, multiplier);
        generateDragonEggs(items, multiplier);
        generateDragonArmor(items, multiplier);
        generateHippogryphItems(items, multiplier);
        generateMiscItems(items, multiplier);

        // Completeness pass: scan the whole iceandfire namespace and lock any gear-like item the
        // curated lists above missed (new/renamed dragonsteel/myrmex/hippogryph/etc. gear). Keyword
        // classification leaves non-gear (food, scales, blood, blocks) untouched. Curated entries win
        // because they are added first and the discovery pass skips ids already present.
        generateDiscoveredItems(items, multiplier);
        generateEpicKnightsAddonItems(items, multiplier);

        RunicSkills.getLOGGER().debug("Ice and Fire Integration: Generated {} lock items", items.size());
        return items;
    }

    // --- Registry-driven discovery (completeness net over the curated lists above) ---

    private static void generateDiscoveredItems(List<LockItem> items, float multiplier) {
        java.util.Set<String> covered = new java.util.HashSet<>();
        for (LockItem li : items) covered.add(li.Item);

        int added = 0;
        for (ResourceLocation id : LockGen.itemsInNamespace(MOD_ID)) {
            String idStr = id.toString();
            if (covered.contains(idStr)) continue;
            LockItem lock = LockGen.gearLock(idStr, iceFireFamilyBase(id.getPath()), multiplier);
            if (lock == null) continue; // not registered or not gear-like
            items.add(lock);
            covered.add(idStr);
            added++;
        }
        if (added > 0) {
            RunicSkills.getLOGGER().debug("Ice and Fire Integration: discovery pass locked {} additional item(s)", added);
        }
    }

    /** Base lock level for an iceandfire item, derived from its material/creature family. */
    static int iceFireFamilyBase(String path) {
        return com.otectus.runicskills.integration.lock.DeeperDarkerLockRules.iceFireFamilyBase(path);
    }

    /**
     * Locks gear from {@code epic_knights_ice_and_fire} using Ice &amp; Fire's own material progression
     * (Dragonsteel 28, Dragonbone/Elemental Dragon 22, Myrmex Venom 16, Myrmex 14). Falls back to native
     * item types for Epic Knights weapon/shield classes whose names omit underscores (e.g. {@code estoc},
     * {@code zweihander}, {@code heatershield}) while leaving crafting materials unlocked.
     */
    private static void generateEpicKnightsAddonItems(List<LockItem> items, float multiplier) {
        final String addonNs = "epic_knights_ice_and_fire";
        if (!ModList.get().isLoaded(addonNs)) return;
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        List<String> disabledMods = cfg.disabledDiscoveredLockMods != null
                ? cfg.disabledDiscoveredLockMods : List.of();
        if (disabledMods.contains(addonNs) || disabledMods.contains("epic_knights")) return;
        List<String> disabledItems = cfg.disabledDiscoveredLockItems != null
                ? cfg.disabledDiscoveredLockItems : List.of();

        int added = 0;
        for (ResourceLocation id : LockGen.itemsInNamespace(addonNs)) {
            String idStr = id.toString();
            if (disabledItems.contains(idStr)) continue;
            int base = iceFireFamilyBase(id.getPath());
            LockItem lock = LockGen.gearLock(idStr, base, multiplier);
            if (lock == null && !LockGen.isNeverGear(id.getPath())) {
                net.minecraft.world.item.Item item = ForgeRegistries.ITEMS.getValue(id);
                if (item != null) {
                    int primary = LockGen.scaled(base, multiplier);
                    int secondary = LockGen.scaled(Math.round(base * 0.7f), multiplier);
                    if (item instanceof net.minecraft.world.item.ArmorItem
                            || item instanceof net.minecraft.world.item.ShieldItem) {
                        lock = skillPairRule(idStr, "endurance", primary, "constitution", secondary);
                    } else if (item instanceof net.minecraft.world.item.TieredItem) {
                        lock = skillPairRule(idStr, "strength", primary, "dexterity", secondary);
                    }
                }
            }
            if (lock != null) {
                items.add(lock);
                added++;
            }
        }
        if (added > 0) {
            RunicSkills.getLOGGER().debug("Ice and Fire Integration: Epic Knights addon locked {} item(s)", added);
        }
    }

    private static LockItem skillPairRule(String itemId, String primarySkill, int primaryLvl,
                                          String secondarySkill, int secondaryLvl) {
        List<LockItem.Skill> skills = new ArrayList<>(2);
        if (primaryLvl >= 2) skills.add(new LockItem.Skill(primarySkill, primaryLvl));
        if (secondaryLvl >= 2) skills.add(new LockItem.Skill(secondarySkill, secondaryLvl));
        return skills.isEmpty() ? null : new LockItem(itemId, skills.toArray(new LockItem.Skill[0]));
    }

    // --- Myrmex Equipment (Level 14-16) ---

    private static void generateMyrmexItems(List<LockItem> items, float multiplier) {
        for (String biome : MYRMEX_BIOMES) {
            String prefix = "myrmex_" + biome;

            // Myrmex chitin armor
            for (String slot : ARMOR_SLOTS) {
                addIfExists(items, prefix + "_" + slot, multiplier,
                        new SkillReq("endurance", 14), new SkillReq("constitution", 10));
            }

            // Myrmex weapons
            addIfExists(items, prefix + "_sword", multiplier,
                    new SkillReq("strength", 14), new SkillReq("dexterity", 10));
            addIfExists(items, prefix + "_pickaxe", multiplier,
                    new SkillReq("building", 14), new SkillReq("strength", 8));
            addIfExists(items, prefix + "_axe", multiplier,
                    new SkillReq("strength", 14), new SkillReq("building", 10));
            addIfExists(items, prefix + "_shovel", multiplier,
                    new SkillReq("building", 12));
            addIfExists(items, prefix + "_hoe", multiplier,
                    new SkillReq("building", 12));

            // Myrmex stinger sword (venom variant)
            addIfExists(items, prefix + "_sword_venom", multiplier,
                    new SkillReq("strength", 16), new SkillReq("dexterity", 12));

            // Myrmex staff
            addIfExists(items, prefix + "_staff", multiplier,
                    new SkillReq("intelligence", 14), new SkillReq("magic", 10));
        }
    }

    // --- Dragon Bone Weapons (Level 20-22) ---

    private static void generateDragonBoneWeapons(List<LockItem> items, float multiplier) {
        // Elemental dragon bone swords
        for (String element : ELEMENTS) {
            addIfExists(items, "dragonbone_sword_" + element, multiplier,
                    new SkillReq("strength", 22), new SkillReq("endurance", 16));
        }
    }

    // --- Dragonsteel Equipment (Level 28) ---

    private static void generateDragonsteelItems(List<LockItem> items, float multiplier) {
        for (String element : ELEMENTS) {
            String prefix = "dragonsteel_" + element;

            // Dragonsteel weapons
            addIfExists(items, prefix + "_sword", multiplier,
                    new SkillReq("strength", 28), new SkillReq("endurance", 20));
            addIfExists(items, prefix + "_pickaxe", multiplier,
                    new SkillReq("building", 28), new SkillReq("strength", 18));
            addIfExists(items, prefix + "_axe", multiplier,
                    new SkillReq("strength", 28), new SkillReq("building", 20));
            addIfExists(items, prefix + "_shovel", multiplier,
                    new SkillReq("building", 26));
            addIfExists(items, prefix + "_hoe", multiplier,
                    new SkillReq("building", 26));

            // Dragonsteel armor
            for (String slot : ARMOR_SLOTS) {
                addIfExists(items, prefix + "_" + slot, multiplier,
                        new SkillReq("endurance", 28), new SkillReq("constitution", 22));
            }
        }
    }

    // --- Dragon Eggs (Level 20-24) ---

    private static void generateDragonEggs(List<LockItem> items, float multiplier) {
        for (String color : DRAGON_COLORS) {
            addIfExists(items, "dragonegg_" + color, multiplier,
                    new SkillReq("fortune", 20), new SkillReq("magic", 16));
        }
    }

    // --- Dragon Armor (for dragons, not players) ---

    private static void generateDragonArmor(List<LockItem> items, float multiplier) {
        for (String element : ELEMENTS) {
            for (String slot : DRAGON_ARMOR_SLOTS) {
                addIfExists(items, "dragonarmor_dragonsteel_" + element + "_" + slot, multiplier,
                        new SkillReq("endurance", 28), new SkillReq("intelligence", 20));
            }
        }
    }

    // --- Hippogryph Items (Level 10-16) ---

    private static void generateHippogryphItems(List<LockItem> items, float multiplier) {
        addIfExists(items, "hippogryph_sword", multiplier,
                new SkillReq("strength", 10), new SkillReq("dexterity", 8));

        addIfExists(items, "iron_hippogryph_armor", multiplier,
                new SkillReq("endurance", 10), new SkillReq("dexterity", 8));
        addIfExists(items, "gold_hippogryph_armor", multiplier,
                new SkillReq("endurance", 8), new SkillReq("dexterity", 6));
        addIfExists(items, "diamond_hippogryph_armor", multiplier,
                new SkillReq("endurance", 16), new SkillReq("dexterity", 12));
    }

    // --- Misc Items ---

    private static void generateMiscItems(List<LockItem> items, float multiplier) {
        addIfExists(items, "bestiary", multiplier,
                new SkillReq("intelligence", 4));

        // Myrmex stinger (raw material / weapon)
        addIfExists(items, "myrmex_stinger", multiplier,
                new SkillReq("strength", 12), new SkillReq("dexterity", 8));
    }

    // --- Event Handlers ---

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLivingHurt(LivingHurtEvent event) {
        if (!isActive()) return;
        if (!isModLoaded()) return;
        Entity source = event.getSource().getEntity();

        // Dragon Slayer: Player attacks Ice and Fire entity -> bonus damage
        if (source instanceof Player player && !player.isCreative()) {
            Entity target = event.getEntity();
            ResourceLocation targetType = ForgeRegistries.ENTITY_TYPES.getKey(target.getType());
            if (targetType != null && MOD_ID.equals(targetType.getNamespace())) {
                if (RegistryPerks.DRAGON_SLAYER != null && RegistryPerks.DRAGON_SLAYER.get().isEnabled(player)) {
                    float bonus = HandlerCommonConfig.HANDLER.instance().dragonSlayerPercent / 100.0f;
                    event.setAmount(DamageMath.safeAmount(event.getAmount(), event.getAmount() * (1.0f + bonus)));
                }
            }
        }

        // Mythic Fortitude: Player takes dragon elemental damage -> reduce damage
        if (event.getEntity() instanceof Player player && !player.isCreative()) {
            DamageSource damageSource = event.getSource();
            ResourceLocation damageType = damageSource.typeHolder().unwrapKey()
                    .map(key -> key.location()).orElse(null);
            if (damageType != null && DRAGON_DAMAGE_TYPES.contains(damageType.toString())) {
                if (RegistryPerks.MYTHIC_FORTITUDE != null && RegistryPerks.MYTHIC_FORTITUDE.get().isEnabled(player)) {
                    float reduction = HandlerCommonConfig.HANDLER.instance().mythicFortitudePercent / 100.0f;
                    event.setAmount(DamageMath.safeAmount(event.getAmount(), event.getAmount() * (1.0f - reduction)));
                }
            }
        }
    }

    /**
     * Dragon Magic — "Dragon-based magical items are stronger".
     *
     * <p>Ice and Fire's magic is carried by items rather than by a spell system: a dragon staff, a
     * dragon-bone wand, a sceptre. Whatever the player is swinging or channelling, its damage is the
     * measurable thing "stronger" can mean, so an Ice and Fire item that is both dragon-themed and
     * magical hits harder. Ordinary dragon-bone weapons are covered by Dragon Bone Mastery instead,
     * which is why the match here requires the item to be one of the magical ones.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onDragonMagicDamage(LivingHurtEvent event) {
        if (!isActive() || !isModLoaded()) return;
        if (!(event.getSource().getEntity() instanceof Player player) || player.isCreative()) return;
        if (RegistryPerks.DRAGON_MAGIC == null || !RegistryPerks.DRAGON_MAGIC.get().isEnabled(player)) return;

        ResourceLocation held = ForgeRegistries.ITEMS.getKey(player.getMainHandItem().getItem());
        if (held == null || !MOD_ID.equals(held.getNamespace())) return;
        if (!isMagicalDragonItem(held.getPath())) return;

        float bonus = HandlerCommonConfig.HANDLER.instance().dragonMagicPercent / 100.0f;
        if (bonus > 0) event.setAmount(DamageMath.safeAmount(event.getAmount(), event.getAmount() * (1.0f + bonus)));
    }

    /** Ice and Fire items that are both dragon-themed and magical rather than merely sharp. */
    private static boolean isMagicalDragonItem(String path) {
        return path.contains("staff") || path.contains("sceptre") || path.contains("scepter")
                || path.contains("wand") || path.contains("amulet") || path.contains("flute")
                || path.contains("dragon_horn") || path.contains("summoning_crystal");
    }

    /**
     * Beast Tamer and Dragon Lore — the two perks about persuading a mythical creature.
     *
     * <p>Ice and Fire tames a hatchling by feeding it, over and over, with its own internal counter
     * that no event exposes. What is exposed is the interaction itself, and the tame state
     * underneath it is plain vanilla: every one of these creatures is a {@link TamableAnimal}. So a
     * feeding attempt that would otherwise only nudge that counter can instead finish the job
     * outright, which is exactly what "easier taming" and "increases taming success" describe.
     *
     * <p>Restricted to hatchlings, because that is what Ice and Fire lets a player tame at all — the
     * perks make an existing path faster, they do not open a new one on a grown dragon. The
     * interaction is left to run afterwards rather than being cancelled, so the feeding animation,
     * the sound and the item cost all still happen.
     */
    @SubscribeEvent
    public void onTameAttempt(net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (!isActive() || !isModLoaded()) return;
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.isCreative()) return;
        if (event.getItemStack().isEmpty()) return;   // an empty hand is not a feeding attempt

        if (!(event.getTarget() instanceof net.minecraft.world.entity.TamableAnimal creature)) return;
        if (creature.isTame() || !creature.isBaby()) return;
        ResourceLocation type = ForgeRegistries.ENTITY_TYPES.getKey(creature.getType());
        if (type == null || !MOD_ID.equals(type.getNamespace())) return;

        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        double chance = 0.0;
        // Beast Tamer is written as odds — "a 1 in N chance" — so it is read as odds.
        if (RegistryPerks.BEAST_TAMER != null && RegistryPerks.BEAST_TAMER.get().isEnabled(player)
                && config.beastTamerProbability > 0) {
            chance += 1.0 / config.beastTamerProbability;
        }
        // Dragon Lore is written as a percentage and applies only to dragons, so it stacks on top
        // for those and does nothing for a hippogryph.
        if (RegistryPerks.DRAGON_LORE != null && RegistryPerks.DRAGON_LORE.get().isEnabled(player)
                && type.getPath().contains("dragon")) {
            chance += config.dragonLorePercent / 100.0;
        }
        if (chance <= 0 || player.getRandom().nextDouble() >= Math.min(1.0, chance)) return;

        creature.tame(player);
    }

    // --- Helpers ---

    private static int applyMultiplier(int baseLevel, float multiplier) {
        if (baseLevel <= 0) return 0;
        return Math.max(2, (int) Math.round(baseLevel * multiplier));
    }

    private static boolean itemExists(String itemId) {
        return ForgeRegistries.ITEMS.containsKey(new ResourceLocation(itemId));
    }

    private record SkillReq(String skill, int level) {}

    private static void addIfExists(List<LockItem> items, String itemName, float multiplier, SkillReq... reqs) {
        String itemId = MOD_ID + ":" + itemName;
        if (!itemExists(itemId)) return;

        List<LockItem.Skill> skills = new ArrayList<>();
        for (SkillReq req : reqs) {
            int level = applyMultiplier(req.level, multiplier);
            if (level >= 2) {
                skills.add(new LockItem.Skill(req.skill, level));
            }
        }

        if (!skills.isEmpty()) {
            items.add(new LockItem(itemId, skills.toArray(new LockItem.Skill[0])));
        }
    }
}
