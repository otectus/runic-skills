package com.otectus.runicskills.integration.lock;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.config.models.LockItem;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ParCoolPresence;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reviewed equipment requirements for ParCool's parkour gear.
 *
 * <p>Traceur's Gloves, Traceur's Boots, and Grappling Hook carry reviewed requirements (scaled to
 * the configured skill cap). The ParCool Guide, Zipline Rope, Hook component, and Zipline Hooks
 * stay ungated.
 */
public final class ParCoolLockProvider implements LockItemProvider {
    public static final String PROVIDER_ID = "parcool";

    private record Entry(String path, Map<String, Integer> requirements) {
        String id() {
            return ParCoolPresence.MOD_ID + ":" + path;
        }
    }

    private static final List<Entry> TABLE = List.of(
            new Entry("traceur_gloves", Map.of("endurance", 6)),
            new Entry("traceur_boots", Map.of("dexterity", 8, "endurance", 6)),
            new Entry("grappling_hook", Map.of("dexterity", 10, "endurance", 8))
    );

    @Override
    public String id() {
        return PROVIDER_ID;
    }

    @Override
    public boolean scalesWithSkillCap() {
        return true;
    }

    @Override
    public boolean isActive(HandlerCommonConfig cfg) {
        // ParCool 3.x is left untouched by the whole integration, gear gates included.
        return ParCoolPresence.isSkillTreeSupported()
                && cfg.enableParCoolIntegration
                && cfg.enableParCoolLockItems;
    }

    @Override
    public List<LockItem> generateLockItems() {
        List<LockItem> items = new ArrayList<>();
        for (Entry entry : TABLE) {
            if (!BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(entry.id()))) continue;
            List<LockItem.Skill> skills = new ArrayList<>();
            entry.requirements().forEach((skill, level) -> skills.add(new LockItem.Skill(skill, level)));
            if (!skills.isEmpty()) {
                items.add(new LockItem(entry.id(), skills.toArray(new LockItem.Skill[0])));
            }
        }
        RunicSkills.getLOGGER().debug("ParCool locks: generated {} lock item(s)", items.size());
        return items;
    }
}
