package com.otectus.runicskills.integration.lock;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.config.models.LockItem;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.List;

/**
 * Tiered item-lock provider for Deeper and Darker ({@code deeperdarker}).
 *
 * <p>Separates Resonarium gear (Diamond-tier, level 16) from Warden gear (endgame post-Netherite,
 * level 26), gates {@code deeperdarker:sonorous_staff} on Magic/Intelligence, and keeps
 * {@code deeperdarker:soul_elytra} aligned with vanilla {@code minecraft:elytra}'s Dexterity 30
 * requirement. Pure tier rules live in {@link DeeperDarkerLockRules}.</p>
 */
public final class DeeperDarkerLockProvider implements LockItemProvider {

    public static final String PROVIDER_ID = "deeperdarker";

    @Override
    public String id() {
        return PROVIDER_ID;
    }

    @Override
    public boolean isActive(HandlerCommonConfig cfg) {
        if (!ModList.get().isLoaded(PROVIDER_ID)) return false;
        List<String> disabled = cfg.disabledDiscoveredLockMods;
        return disabled == null || !disabled.contains(PROVIDER_ID);
    }

    @Override
    public List<LockItem> generateLockItems() {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        float mult = cfg.discoveredLockLevelMultiplier;
        List<String> disabledItems = cfg.disabledDiscoveredLockItems != null
                ? cfg.disabledDiscoveredLockItems : List.of();

        List<LockItem> items = new ArrayList<>();
        for (ResourceLocation id : LockGen.itemsInNamespace(PROVIDER_ID)) {
            String itemId = id.toString();
            if (disabledItems.contains(itemId)) continue;
            String path = id.getPath();

            List<LockItem.Skill> special = DeeperDarkerLockRules.classifySpecial(path, mult);
            List<LockItem.Skill> skills;
            String outcome;
            if (special != null) {
                if (special.isEmpty()) continue;
                skills = special;
                outcome = "curated";
            } else {
                int base = DeeperDarkerLockRules.tierBaseForPath(path);
                skills = LockGen.classifyGear(path, base, mult);
                if (skills.isEmpty()) continue;
                outcome = "requirements";
            }

            LockItem rule = new LockItem(itemId, skills.toArray(new LockItem.Skill[0]));
            rule.Source = PROVIDER_ID + ":" + outcome;
            items.add(rule);
        }
        if (!items.isEmpty()) {
            RunicSkills.getLOGGER().debug("Deeper and Darker locks: generated {} lock item(s)", items.size());
        }
        return items;
    }
}
