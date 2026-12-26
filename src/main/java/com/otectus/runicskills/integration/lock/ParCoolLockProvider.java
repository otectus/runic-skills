package com.otectus.runicskills.integration.lock;

import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.integration.ParCoolPresence;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reviewed typed equipment requirements for ParCool's parkour gear.
 *
 * <p>Traceur's Gloves and Traceur's Boots gate {@link LockAction#EQUIP} and {@link LockAction#USE};
 * Grappling Hook gates {@link LockAction#USE}. All requirements scale relative to the reference cap
 * of 32 and yield automatically to explicit datapack or manual operator overrides. On ParCool 3.x
 * (where none of the three items exist), {@link BuiltInRegistries#ITEM} checks omit them cleanly
 * while {@link LockProviderRegistry}'s {@code parcool:} ownership claim keeps the ParCool Guide and
 * zipline items ungated.
 */
public final class ParCoolLockProvider implements TypedGateProvider {
    public static final String PROVIDER_ID = "parcool";

    private static final Set<LockAction> WEARABLE_ACTIONS = Set.of(LockAction.EQUIP, LockAction.USE);
    private static final Set<LockAction> HAND_USE_ACTIONS = Set.of(LockAction.USE);

    private record Entry(String path, Set<LockAction> actions, Map<String, Integer> requirements) {
        ResourceLocation id() {
            return ResourceLocation.fromNamespaceAndPath(ParCoolPresence.MOD_ID, path);
        }
    }

    private static final List<Entry> TABLE = List.of(
            new Entry("traceur_gloves", WEARABLE_ACTIONS, Map.of("endurance", 6)),
            new Entry("traceur_boots", WEARABLE_ACTIONS, Map.of("dexterity", 8, "endurance", 6)),
            new Entry("grappling_hook", HAND_USE_ACTIONS, Map.of("dexterity", 10, "endurance", 8))
    );

    @Override
    public String id() {
        return PROVIDER_ID;
    }

    @Override
    public boolean isActive(HandlerCommonConfig cfg) {
        return ParCoolPresence.isSupported()
                && cfg.enableParCoolIntegration
                && cfg.enableParCoolLockItems;
    }

    @Override
    public List<GateRule> generateGateRules() {
        List<GateRule> rules = new ArrayList<>();
        for (Entry entry : TABLE) {
            ResourceLocation itemId = entry.id();
            if (!BuiltInRegistries.ITEM.containsKey(itemId)) continue;
            rules.add(GateRule.requiring(
                    GateTarget.item(itemId),
                    entry.actions(),
                    entry.requirements(),
                    GateSource.CURATED_PROFILE,
                    PROVIDER_ID + ":" + entry.path(),
                    GateRule.SCALING_REFERENCE_32,
                    1.0));
        }
        RunicSkills.getLOGGER().debug("ParCool locks: generated {} typed gate rule(s)", rules.size());
        return rules;
    }
}
