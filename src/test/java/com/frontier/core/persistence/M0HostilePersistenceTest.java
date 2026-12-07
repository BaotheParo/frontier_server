package com.frontier.core.persistence;

import com.frontier.core.economy.PlayerAccount;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class M0HostilePersistenceTest {

    private static final Logger LOGGER = Logger.getLogger(M0HostilePersistenceTest.class.getName());

    @Test
    void dialectParsingAcceptsCaseVariantsAndRejectsInvalidValues() {
        assertEquals(StorageDialect.SQLITE, StorageDialect.fromString("sqlite"));
        assertEquals(StorageDialect.SQLITE, StorageDialect.fromString("SQLITE"));
        assertEquals(StorageDialect.MARIADB, StorageDialect.fromString("MariaDB"));
        assertEquals(StorageDialect.POSTGRESQL, StorageDialect.fromString("postgresql"));

        assertThrows(IllegalArgumentException.class, () -> StorageDialect.fromString(null));
        assertThrows(IllegalArgumentException.class, () -> StorageDialect.fromString("  \t"));
        assertThrows(IllegalArgumentException.class, () -> StorageDialect.fromString("oracle"));
    }

    @Test
    void emptyBatchDoesNotWriteAndBatchRestoresPooledAutoCommit(@TempDir Path tempDir) throws Exception {
        StorageProvider provider = StorageFactory.create(StorageDialect.SQLITE, tempDir, "empty.db", 1, LOGGER);
        try {
            SqliteAccountDao dao = new SqliteAccountDao(provider);
            dao.initializeSchema();

            dao.upsertBatch(List.of());
            UUID uuid = UUID.randomUUID();
            assertTrue(dao.findByUuid(uuid).isEmpty());

            dao.upsertBatch(List.of(new PlayerAccount(uuid, "batch", 42L, 7L)));
            try (Connection conn = provider.getConnection()) {
                assertTrue(conn.getAutoCommit(), "pooled connection must be returned in auto-commit mode");
            }
            dao.upsert(new PlayerAccount(uuid, "after-batch", 43L, 8L));
            PlayerAccount loaded = dao.findByUuid(uuid).orElseThrow();
            assertEquals("after-batch", loaded.getUsername());
            assertEquals(43L, loaded.getXu());
            assertEquals(8L, loaded.getGlory());
        } finally {
            provider.shutdown();
        }
    }

    @Test
    void failedBatchRollsBackEarlierRowsAndPreservesSqlCause(@TempDir Path tempDir) throws Exception {
        StorageProvider provider = StorageFactory.create(StorageDialect.SQLITE, tempDir, "rollback.db", 1, LOGGER);
        try {
            SqliteAccountDao dao = new SqliteAccountDao(provider);
            dao.initializeSchema();
            try (Connection conn = provider.getConnection(); Statement stmt = conn.createStatement()) {
                stmt.execute("CREATE TRIGGER reject_batch BEFORE INSERT ON accounts "
                        + "WHEN NEW.username = 'reject' BEGIN SELECT RAISE(ABORT, 'forced failure'); END;");
            }

            UUID goodUuid = UUID.randomUUID();
            StorageException exception = assertThrows(StorageException.class, () -> dao.upsertBatch(List.of(
                    new PlayerAccount(goodUuid, "good", 1L, 0L),
                    new PlayerAccount(UUID.randomUUID(), "reject", 2L, 0L)
            )));
            assertTrue(exception.getCause() instanceof SQLException);
            assertTrue(dao.findByUuid(goodUuid).isEmpty(), "earlier row must roll back with the failed batch");
            try (Connection conn = provider.getConnection()) {
                assertTrue(conn.getAutoCommit());
            }
        } finally {
            provider.shutdown();
        }
    }

    @Test
    void shutdownDrainsQueuedWritesBeforeClosingPoolAndReleasesDatabase(@TempDir Path tempDir) throws Exception {
        Path dbPath = tempDir.resolve("drain.db");
        StorageProvider provider = StorageFactory.create(StorageDialect.SQLITE, tempDir, "drain.db", 1, LOGGER);
        SqliteAccountDao dao = new SqliteAccountDao(provider);
        dao.initializeSchema();
        CountDownLatch completed = new CountDownLatch(1);
        UUID uuid = UUID.randomUUID();

        provider.executeAsync(() -> {
            dao.upsert(new PlayerAccount(uuid, "queued", Long.MAX_VALUE, Long.MAX_VALUE));
            completed.countDown();
        });
        provider.shutdown();

        assertTrue(completed.await(0, TimeUnit.MILLISECONDS), "shutdown must drain the queued write");
        StorageProvider reopened = StorageFactory.create(StorageDialect.SQLITE, tempDir, "drain.db", 1, LOGGER);
        try {
            PlayerAccount persisted = new SqliteAccountDao(reopened).findByUuid(uuid).orElseThrow();
            assertEquals(Long.MAX_VALUE, persisted.getXu());
            assertEquals(Long.MAX_VALUE, persisted.getGlory());
        } finally {
            reopened.shutdown();
        }
        assertTrue(java.nio.file.Files.exists(dbPath));
    }
}
