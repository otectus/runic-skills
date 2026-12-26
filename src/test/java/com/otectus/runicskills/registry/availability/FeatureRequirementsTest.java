package com.otectus.runicskills.registry.availability;

import com.google.gson.JsonParser;
import com.otectus.runicskills.registry.availability.FeatureRequirements.Requirement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a pack author gets back for a requirement file, right or wrong. */
class FeatureRequirementsTest {

    private final Map<Availability.Key, List<Requirement>> read = new HashMap<>();
    private final List<String> errors = new ArrayList<>();

    private void read(String json) {
        FeatureRequirements.read(JsonParser.parseString(json), key -> !key.id().getPath().equals("no_such_perk"), read, errors);
    }

    @Test
    void readsEveryFieldAndDefaultsToTheRunicNamespace() {
        read("""
                {"_comment": "kept for people",
                 "perks": {"summoner": {"all_of": ["create", {"mod": "botania", "version": "[1.20,2)"}],
                                        "any_of": ["waystones"], "items": ["#c:gems", "minecraft:stick"],
                                        "reason": "Needs our tech stage"}},
                 "powers": {"other:thing": {"enabled": false}},
                 "titles": {"rookie": {"all_of": ["create"]}}}""");
        assertEquals(List.of(), errors);
        Requirement perk = read.entrySet().stream()
                .filter(e -> e.getKey().id().toString().equals("runicskills:summoner")).findFirst().orElseThrow().getValue().get(0);
        assertEquals(2, perk.allOf().size());
        assertEquals("botania", perk.allOf().get(1).modId());
        assertTrue(perk.allOf().get(1).range() != null && perk.allOf().get(0).range() == null);
        assertEquals(List.of("#c:gems", "minecraft:stick"), perk.items());
        assertEquals("Needs our tech stage", perk.reason());
        assertFalse(read.entrySet().stream().filter(e -> e.getKey().kind() == FeatureKind.POWER)
                .findFirst().orElseThrow().getValue().get(0).enabled());
        assertTrue(read.keySet().stream().anyMatch(key -> key.kind() == FeatureKind.TITLE && key.id().getPath().equals("rookie")));
    }

    /** Two packs may constrain one feature; the second must not lift what the first asked for. */
    @Test
    void severalFilesAddUp() {
        read("{\"perks\": {\"summoner\": {\"enabled\": false}}}");
        read("{\"perks\": {\"runicskills:summoner\": {\"all_of\": [\"create\"]}}}");
        assertEquals(1, read.size());
        assertEquals(2, read.values().iterator().next().size());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "[]                                                              | JSON object",
            "{\"perk\": {}}                                                  | unknown field \"perk\"",
            "{\"perks\": []}                                                 | must be an object",
            "{\"perks\": {\"no_such_perk\": {\"enabled\": false}}}           | no perk is registered under runicskills:no_such_perk",
            "{\"perks\": {\"Bad Id\": {\"enabled\": false}}}                 | Bad Id",
            "{\"perks\": {\"summoner\": {}}}                                 | requires nothing",
            "{\"perks\": {\"summoner\": {\"allof\": [\"create\"]}}}          | unknown field \"allof\"",
            "{\"perks\": {\"summoner\": {\"all_of\": [\"Create Mod\"]}}}     | is not a mod id",
            "{\"perks\": {\"summoner\": {\"all_of\": [{\"mod\": \"create\", \"version\": \"[1\"}]}}} | is not a version range",
            "{\"perks\": {\"summoner\": {\"items\": [\"not an id\"]}}}       | not an id"})
    void namesTheMistakeAndSkipsTheEntry(String json, String message) {
        read(json);
        assertEquals(1, errors.size(), errors::toString);
        assertTrue(errors.get(0).contains(message), errors.get(0));
        assertTrue(read.isEmpty(), "an entry with a mistake must not apply in part");
    }

    /** One bad entry must not cost the pack the rest of its file. */
    @Test
    void keepsTheGoodEntriesOfAFileWithABadOne() {
        read("{\"perks\": {\"summoner\": {}, \"haste\": {\"enabled\": false}, \"no_such_perk\": {\"enabled\": false}}}");
        assertEquals(2, errors.size());
        assertEquals(1, read.size());
    }
}
