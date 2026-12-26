package com.otectus.runicskills.registry.availability;

import com.otectus.runicskills.support.ProjectRoot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Registered ids, read from source because the registries need a running loader. */
final class FeatureIds {

    private static final Path REGISTRY = ProjectRoot.path("src/main/java/com/otectus/runicskills/registry");

    private FeatureIds() {
    }

    static Set<String> registered(FeatureKind kind) throws IOException {
        return switch (kind) {
            case PERK -> find("RegistryPerks.java", "registerPerk\\(\\s*\"([a-z0-9_]+)\"");
            case PASSIVE -> find("RegistryPassives.java", "(?:registerPassive\\(|integrated\\(\\w+, )\"([a-z0-9_]+)\"");
            case POWER -> find("RegistryPowers.java", "(?:issPower|crossPower)\\(\\s*\"([a-z0-9_]+)\"");
            case TITLE -> find("../handler/HandlerTitlesConfig.java", "new TitleModel\\(\"([a-z0-9_]+)\"");
        };
    }

    static Set<String> inertPowers() throws IOException {
        return find("content/ContentStatusIndex.java", "Map\\.entry\\(\"([a-z0-9_]+)\",\\s*ContentStatus\\.INERT\\)");
    }

    private static Set<String> find(String file, String pattern) throws IOException {
        Set<String> ids = new LinkedHashSet<>();
        Matcher matcher = Pattern.compile(pattern).matcher(Files.readString(REGISTRY.resolve(file)));
        while (matcher.find()) ids.add(matcher.group(1));
        return ids;
    }
}
