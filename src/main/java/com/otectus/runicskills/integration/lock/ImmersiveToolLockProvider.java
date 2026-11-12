package com.otectus.runicskills.integration.lock;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.config.models.LockItem;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ImmersivePresence;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The reviewed id requirements on the Immersive series' hand tools.
 *
 * <p>Smithing tongs and hammers come in the four vanilla tool tiers and a tier decides how much
 * minigame time a smith gets, so they ladder like Tinkers' materials: stone is the entry tool and
 * ungated, iron, diamond and netherite ask more Tinkering. The jeweler's fine pliers and diamond lap
 * are the precision tools and ask Fortune. Knives, awls, bark, the emery lap, guides, handbooks and
 * design sketches are materials or knowledge and are never gated.
 *
 * <p>Untyped id rules are right here because a tool is used, not operated: the reviewed
 * {@code INTERACT_BLOCK} rules on the stations are {@link ImmersiveStationGateProvider}'s. Common
 * code, no Immersive type named, so it sits in the registry's static initialiser; every id is checked
 * against the item registry before a rule is emitted, so a renamed item costs one rule and no crash.
 */
public final class ImmersiveToolLockProvider implements LockItemProvider {
    public static final String PROVIDER_ID = "immersive_tools";

    /** One reviewed tool: its item, its mod, and the requirements at cap 32. */
    public record Tool(String modId, String path, Map<String, Integer> requirements) {
        public String id() {
            return modId + ":" + path;
        }
    }

    public static final List<Tool> TABLE = List.of(
            new Tool(ImmersivePresence.SMITHING, "iron_smithing_tongs", Map.of("tinkering", 6)),
            new Tool(ImmersivePresence.SMITHING, "iron_smithing_hammer", Map.of("tinkering", 6)),
            new Tool(ImmersivePresence.SMITHING, "diamond_smithing_tongs", Map.of("tinkering", 14)),
            new Tool(ImmersivePresence.SMITHING, "diamond_smithing_hammer", Map.of("tinkering", 14)),
            new Tool(ImmersivePresence.SMITHING, "netherite_smithing_tongs", Map.of("tinkering", 22)),
            new Tool(ImmersivePresence.SMITHING, "netherite_smithing_hammer", Map.of("tinkering", 22)),
            new Tool(ImmersivePresence.JEWELRY, "jewelers_pliers", Map.of("fortune", 4)),
            new Tool(ImmersivePresence.JEWELRY, "fine_pliers", Map.of("fortune", 12)),
            new Tool(ImmersivePresence.JEWELRY, "diamond_lap", Map.of("fortune", 12)));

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
        if (!cfg.enableImmersiveLockItems) return false;
        return TABLE.stream().anyMatch(tool -> ImmersivePresence.isLoaded(tool.modId())
                && ImmersiveStationGateProvider.enabledFor(cfg, tool.modId()));
    }

    @Override
    public List<LockItem> generateLockItems() {
        HandlerCommonConfig cfg = HandlerCommonConfig.HANDLER.instance();
        List<LockItem> items = new ArrayList<>();
        for (Tool tool : TABLE) {
            if (!ImmersivePresence.isLoaded(tool.modId()) || !ImmersiveStationGateProvider.enabledFor(cfg, tool.modId())) continue;
            if (!ForgeRegistries.ITEMS.containsKey(new ResourceLocation(tool.id()))) continue;
            Map<String, Integer> scaled = ImmersiveStationGateProvider.scale(tool.requirements(), cfg.immersiveLevelMultiplier);
            List<LockItem.Skill> skills = new ArrayList<>();
            scaled.forEach((skill, level) -> skills.add(new LockItem.Skill(skill, level)));
            if (!skills.isEmpty()) items.add(new LockItem(tool.id(), skills.toArray(new LockItem.Skill[0])));
        }
        RunicSkills.getLOGGER().debug("Immersive tools: generated {} lock item(s)", items.size());
        return items;
    }
}
