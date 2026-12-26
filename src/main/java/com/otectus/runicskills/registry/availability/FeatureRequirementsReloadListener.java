package com.otectus.runicskills.registry.availability;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.otectus.runicskills.RunicSkills;
import com.otectus.runicskills.registry.RegistryPassives;
import com.otectus.runicskills.registry.RegistryPerks;
import com.otectus.runicskills.registry.RegistryPowers;
import com.otectus.runicskills.registry.availability.FeatureRequirements.Requirement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.otectus.runicskills.registry.RegistryTitles;

/** Reads {@code data/<namespace>/feature_requirements/*.json} into {@link FeatureRequirements}. */
public final class FeatureRequirementsReloadListener extends SimpleJsonResourceReloadListener {

    public static final String FOLDER = "feature_requirements";
    private static final Gson GSON = new GsonBuilder().setLenient().create();

    public FeatureRequirementsReloadListener() {
        super(GSON, FOLDER);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<Availability.Key, List<Requirement>> next = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> file : files.entrySet()) {
            List<String> errors = new ArrayList<>();
            FeatureRequirements.read(file.getValue(), FeatureRequirementsReloadListener::registered, next, errors);
            for (String error : errors) {
                RunicSkills.getLOGGER().error("Feature requirements data/{}/{}/{}.json: {}",
                        file.getKey().getNamespace(), FOLDER, file.getKey().getPath(), error);
            }
        }
        FeatureRequirements.replaceAll(next);
        if (!next.isEmpty()) {
            RunicSkills.getLOGGER().info("Datapacks add requirements to {} feature(s).", next.size());
        }
    }

    private static boolean registered(Availability.Key key) {
        return switch (key.kind()) {
            case PERK -> RegistryPerks.PERKS_REGISTRY.get().containsKey(key.id());
            case PASSIVE -> RegistryPassives.PASSIVES_REGISTRY.get().containsKey(key.id());
            case POWER -> RegistryPowers.POWERS_REGISTRY.get().containsKey(key.id());
            case TITLE -> RegistryTitles.TITLES_REGISTRY.get().containsKey(key.id());
        };
    }
}
