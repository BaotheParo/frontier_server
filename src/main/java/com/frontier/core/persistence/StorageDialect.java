package com.frontier.core.persistence;

import java.util.Locale;

/**
 * Supported persistence backend dialects (SQLite for M0-M2; MariaDB/PostgreSQL for M3+).
 */
public enum StorageDialect {
    SQLITE,
    MARIADB,
    POSTGRESQL;

    /**
     * Parses a dialect string case-insensitively.
     *
     * @param raw raw dialect identifier (e.g. "sqlite", "mariadb", "postgresql", "postgres")
     * @return parsed {@link StorageDialect}
     * @throws IllegalArgumentException if {@code raw} is null, blank, or does not match a known dialect
     */
    public static StorageDialect fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Storage dialect must not be null or blank");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if ("POSTGRES".equals(normalized)) {
            return POSTGRESQL;
        }
        try {
            return StorageDialect.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unsupported storage dialect: '" + raw + "'", ex);
        }
    }
}
