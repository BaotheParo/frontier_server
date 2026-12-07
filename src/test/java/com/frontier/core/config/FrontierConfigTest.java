package com.frontier.core.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class FrontierConfigTest {

    @Test
    void blankDiscordTokensEnableDryRun() {
        assertTrue(config("").isDiscordDryRun());
        assertTrue(config(" \t\n").isDiscordDryRun());
    }

    private static FrontierConfig config(String token) {
        return new FrontierConfig("world", 0, 0, 350, 900, 1600, "frontier.db", 1,
                500, 0, token, "", "", "23:30");
    }
}
