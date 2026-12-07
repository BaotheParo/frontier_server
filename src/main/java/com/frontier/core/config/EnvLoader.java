package com.frontier.core.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Lightweight .env loader that falls back to OS environment variables.
 */
public final class EnvLoader {

    private final Map<String, String> values = new HashMap<>();

    public EnvLoader(Path envPath, Logger logger) {
        if (envPath != null && Files.isRegularFile(envPath)) {
            try {
                for (String rawLine : Files.readAllLines(envPath, StandardCharsets.UTF_8)) {
                    String line = rawLine.trim();
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    int eq = line.indexOf('=');
                    if (eq <= 0) {
                        continue;
                    }
                    String key = line.substring(0, eq).trim();
                    String val = line.substring(eq + 1).trim();
                    if ((val.startsWith("\"") && val.endsWith("\"")) || (val.startsWith("'") && val.endsWith("'"))) {
                        if (val.length() >= 2) {
                            val = val.substring(1, val.length() - 1);
                        }
                    }
                    values.put(key, val);
                }
            } catch (IOException ex) {
                logger.warning("Failed to read .env at " + envPath + ": " + ex.getMessage());
            }
        }
    }

    public String resolve(String envKey, String configFallback) {
        String fromEnv = System.getenv(envKey);
        if (fromEnv != null && !fromEnv.isBlank()) {
            return fromEnv.trim();
        }
        String fromDotEnv = values.get(envKey);
        if (fromDotEnv != null && !fromDotEnv.isBlank()) {
            return fromDotEnv.trim();
        }
        return configFallback == null ? "" : configFallback.trim();
    }
}
