package com.otectus.runicskills.registry.availability;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.otectus.runicskills.handler.HandlerCommonConfig;
import org.junit.jupiter.api.Test;
import com.otectus.runicskills.support.ProjectRoot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The manifest has to name real things, and players have to be able to read every answer it gives. */
class FeatureManifestTest {

    private static JsonObject lang() throws IOException {
        return JsonParser.parseString(Files.readString(
                ProjectRoot.path("src/main/resources/assets/runicskills/lang/en_us.json"))).getAsJsonObject();
    }

    /** A misspelt id would leave its feature without a rule, and therefore always available. */
    @Test
    void everyRuleNamesARegisteredFeature() throws IOException {
        for (FeatureKind kind : FeatureKind.values()) {
            Set<String> unknown = FeatureManifest.rules(kind).stream().map(FeatureRule::id)
                    .collect(Collectors.toCollection(TreeSet::new));
            unknown.removeAll(FeatureIds.registered(kind));
            assertTrue(unknown.isEmpty(), "The manifest names " + kind.id() + " ids nobody registers: " + unknown);
        }
    }

    /** A family prefix is a promise about the owner; a new member must not slip in without a rule. */
    @Test
    void everyFamilyMemberHasARule() throws IOException {
        for (FeatureKind kind : FeatureKind.values()) {
            for (String id : FeatureIds.registered(kind)) {
                if (id.matches("(?:tc|ims|imt|imj|ime|ima|ss|sm|tom|tide|ars|parcool)_.*")) {
                    assertTrue(FeatureManifest.rule(kind, id) != null, kind.id() + " " + id + " has no dependency rule");
                }
            }
        }
    }

    /** A standalone behaviour that is not described would promise the integration's effect. */
    @Test
    void exactlyTheFallbackFeaturesDescribeAStandaloneBehaviour() throws IOException {
        Set<String> declared = FeatureManifest.all().stream().filter(FeatureRule::fallback)
                .map(rule -> rule.kind().id() + ".runicskills." + rule.id() + ".description.fallback")
                .collect(Collectors.toCollection(TreeSet::new));
        Set<String> described = lang().keySet().stream().filter(key -> key.endsWith(".description.fallback"))
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(declared, described);
        assertFalse(declared.isEmpty());
    }

    @Test
    void everyReasonHasAText() throws IOException {
        JsonObject lang = lang();
        for (FeatureAvailability.Reason reason : FeatureAvailability.Reason.values()) {
            if (reason == FeatureAvailability.Reason.NONE) continue;
            for (String[] args : reason.optionalName ? new String[][]{{}, {"x"}} : new String[][]{{"x"}}) {
                String key = FeatureAvailability.unavailable(reason, args).langKey();
                assertTrue(lang.has(key), "en_us.json has no " + key);
            }
        }
    }

    @Test
    void everySwitchIsAConfigField() throws ReflectiveOperationException {
        for (Integration integration : Integration.values()) {
            if (integration.switchKey() == null) continue;
            assertEquals(boolean.class, HandlerCommonConfig.class.getField(integration.switchKey()).getType(),
                    integration + " names a switch that is not a boolean config field");
        }
    }

    @Test
    void anyOfSkipsPlatformOmittedAlternativeWhenSupportedOneExists() {
        FeatureRule rule = FeatureManifest.rule(FeatureKind.PERK, "draconic_fury");
        assertTrue(rule != null && rule.anyOf().contains(Integration.ICE_AND_FIRE)
                && rule.anyOf().contains(Integration.SAINTS_DRAGONS));
        FeatureAvailability problem = rule.integrationProblem();
        assertTrue(problem != null);
        assertEquals(FeatureAvailability.Reason.MISSING_MOD, problem.reason());
        assertEquals("Ice and Fire", problem.args().get(0));
    }

    /** {@code -PupdateFeatureMatrix=true} rewrites the generated part instead of comparing it. */
    @Test
    void theDocumentedMatrixMatchesTheManifest() throws IOException {
        String document = Files.readString(FeatureMatrixDocument.FILE);
        int begin = document.indexOf(FeatureMatrixDocument.BEGIN);
        int end = document.indexOf(FeatureMatrixDocument.END);
        assertTrue(begin >= 0 && end > begin, FeatureMatrixDocument.FILE + " has lost its generated-section markers");
        String expected = FeatureMatrixDocument.BEGIN + "\n\n" + FeatureMatrixDocument.generate();
        if (Boolean.getBoolean("runicskills.updateFeatureMatrix")) {
            Files.writeString(FeatureMatrixDocument.FILE, document.substring(0, begin) + expected + document.substring(end));
            return;
        }
        assertEquals(expected, document.substring(begin, end),
                FeatureMatrixDocument.FILE + " is out of date; run the unit tests with -PupdateFeatureMatrix=true");
    }
}
