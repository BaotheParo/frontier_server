package com.frontier.core.persistence;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * Factory creating dialect-specific {@link StorageProvider} instances.
 */
public final class StorageFactory {

    private StorageFactory() {
    }

    /**
     * Creates a {@link StorageProvider} for the requested {@link StorageDialect}.
     *
     * @param dialect      configured storage dialect
     * @param dataFolder   plugin data folder
     * @param databaseFile database file name (used by SQLite)
     * @param poolSize     maximum connection pool size
     * @param logger       plugin logger
     * @return initialized {@link StorageProvider}
     * @throws SQLException                  if SQL initialization fails
     * @throws IOException                   if directory/file creation fails
     * @throws UnsupportedOperationException if {@code dialect} is {@link StorageDialect#MARIADB} or {@link StorageDialect#POSTGRESQL}
     */
    public static StorageProvider create(
            StorageDialect dialect,
            Path dataFolder,
            String databaseFile,
            int poolSize,
            Logger logger
    ) throws SQLException, IOException {
        Objects.requireNonNull(dialect, "dialect must not be null");
        Objects.requireNonNull(dataFolder, "dataFolder must not be null");
        Objects.requireNonNull(logger, "logger must not be null");

        return switch (dialect) {
            case SQLITE -> new SqliteStorageProvider(dataFolder.resolve(databaseFile), poolSize, logger);
            case MARIADB, POSTGRESQL -> throw new UnsupportedOperationException(
                    "Storage dialect " + dialect + " is scheduled for M3 migration"
            );
        };
    }
}
