package com.otectus.runicskills.gametest.availability;

import com.otectus.runicskills.common.capability.SkillCapability;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.RegistrySkills;
import com.otectus.runicskills.registry.availability.Availability;
import com.otectus.runicskills.registry.availability.FeatureKind;
import com.otectus.runicskills.registry.availability.FeatureRequirements;
import com.otectus.runicskills.registry.availability.FeatureRequirements.Requirement;
import com.otectus.runicskills.registry.powers.Power;
import com.otectus.runicskills.registry.powers.PowerTier;
import com.otectus.runicskills.registry.skill.Skill;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Shared setup for the availability tests. Everything here is undone inside one test method. */
final class AvailabilityFixtures {

    private AvailabilityFixtures() {
    }

    /**
     * Takes features away for as long as it is open, the way a datapack does. Uninstalling a mod
     * reaches the same code: everything after {@link Availability} only sees the answer.
     */
    static final class Withdrawn implements AutoCloseable {
        private final Map<Availability.Key, List<Requirement>> before = FeatureRequirements.snapshot();

        Withdrawn(FeatureKind kind, ResourceLocation... ids) {
            Map<Availability.Key, List<Requirement>> next = FeatureRequirements.snapshot();
            for (ResourceLocation id : ids) {
                List<Requirement> all = new ArrayList<>(next.getOrDefault(new Availability.Key(kind, id), List.of()));
                all.add(new Requirement(List.of(), List.of(), List.of(), false, null));
                next.put(new Availability.Key(kind, id), all);
            }
            FeatureRequirements.replaceAll(next);
        }

        @Override
        public void close() {
            FeatureRequirements.replaceAll(before);
        }
    }

    static SkillCapability mastered(ServerPlayer player) {
        SkillCapability capability = SkillCapability.get(player);
        if (capability == null) throw new GameTestAssertException("player has no skill capability");
        for (Skill skill : RegistrySkills.getCachedValues()) {
            capability.setSkillLevel(skill, HandlerCommonConfig.HANDLER.instance().skillMaxLevel);
        }
        return capability;
    }

    /** Usable Powers of one tier, optionally of one school. */
    static List<Power> usablePowers(PowerTier tier, ResourceLocation school) {
        return RegistryPowers.getCachedValues().stream()
                .filter(p -> p.getTier() == tier && (school == null || school.equals(p.getSchoolId())))
                .filter(p -> Availability.of(p).usable()).toList();
    }

    static void check(boolean condition, String problem) {
        if (!condition) throw new GameTestAssertException(problem);
    }
}
