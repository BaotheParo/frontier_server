package com.frontier.core.item;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class CuratedSeedTest {

    @Test
    void parsesSeedLooksUpItemsContractsAndWeightsWithinContentBudgets() throws Exception {
        var stream = getClass().getClassLoader().getResourceAsStream("data/curated-seed.json");
        assertNotNull(stream);
        CuratedSeed seed;
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            seed = CuratedSeed.parse(reader);
        }

        assertTrue(seed.culinaryBuffs().size() <= 15);
        assertEquals(8, seed.gemRelics().size());
        assertTrue(seed.contractsAndBounties().size() >= 25 && seed.contractsAndBounties().size() <= 30);
        assertEquals("brew_barley_ale", seed.findItem("brew_barley_ale").orElseThrow().get("id").getAsString());
        assertEquals("bounty_cave_spider", seed.findContract("bounty_cave_spider").orElseThrow().get("id").getAsString());
        JsonObject gem = seed.findItem("gem_ruby").orElseThrow();
        assertEquals(0.5, gem.get("weight").getAsDouble());
        assertTrue(seed.findItem("missing_item").isEmpty());
    }
}
