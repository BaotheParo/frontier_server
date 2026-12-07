package com.frontier.core.persistence;

import com.frontier.core.economy.PlayerAccount;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteAccountDaoTest {

    private static final Logger LOGGER = Logger.getLogger(SqliteAccountDaoTest.class.getName());

    private StorageProvider provider;

    @AfterEach
    void tearDown() {
        if (provider != null) {
            provider.shutdown();
            provider = null;
        }
    }

    @Test
    void initializeSchemaIsIdempotentAndReturnsEmptyForUnknownUuid(@TempDir Path tempDir) throws Exception {
        provider = StorageFactory.create(StorageDialect.SQLITE, tempDir, "test.db", 2, LOGGER);
        SqliteAccountDao dao = new SqliteAccountDao(provider);

        dao.initializeSchema();
        dao.initializeSchema();

        assertTrue(dao.findByUuid(UUID.randomUUID()).isEmpty());
    }

    @Test
    void upsertInsertsAndUpdatesWithoutDuplicatingRows(@TempDir Path tempDir) throws Exception {
        provider = StorageFactory.create(StorageDialect.SQLITE, tempDir, "test.db", 2, LOGGER);
        SqliteAccountDao dao = new SqliteAccountDao(provider);
        dao.initializeSchema();

        UUID uuid = UUID.randomUUID();
        dao.upsert(new PlayerAccount(uuid, "Alice", 500L, 10L));
        dao.upsert(new PlayerAccount(uuid, "AliceRenamed", 1250L, 45L));

        Optional<PlayerAccount> loaded = dao.findByUuid(uuid);
        assertTrue(loaded.isPresent());
        assertEquals("AliceRenamed", loaded.get().getUsername());
        assertEquals(1250L, loaded.get().getXu());
        assertEquals(45L, loaded.get().getGlory());

        try (Connection conn = provider.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM accounts WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(1, rs.getInt(1));
            }
        }
    }

    @Test
    void upsertBatchPersistsMultipleAccountsWithLargeLongPrecision(@TempDir Path tempDir) throws Exception {
        provider = StorageFactory.create(StorageDialect.SQLITE, tempDir, "test.db", 2, LOGGER);
        SqliteAccountDao dao = new SqliteAccountDao(provider);
        dao.initializeSchema();

        UUID u1 = UUID.randomUUID();
        UUID u2 = UUID.randomUUID();
        long largeXu = 5_000_000_000L;
        long largeGlory = 9_000_000_123L;

        dao.upsertBatch(List.of(
                new PlayerAccount(u1, "Whale", largeXu, largeGlory),
                new PlayerAccount(u2, "Explorer", 750L, 12L)
        ));

        PlayerAccount loaded1 = dao.findByUuid(u1).orElseThrow();
        PlayerAccount loaded2 = dao.findByUuid(u2).orElseThrow();

        assertEquals(largeXu, loaded1.getXu());
        assertEquals(largeGlory, loaded1.getGlory());
        assertEquals("Whale", loaded1.getUsername());
        assertEquals(750L, loaded2.getXu());
        assertEquals(12L, loaded2.getGlory());
    }

    @Test
    void drainAsyncWritesCompletesQueuedWritesAndKeepsPoolOpenForSubsequentFlush(@TempDir Path tempDir) throws Exception {
        provider = StorageFactory.create(StorageDialect.SQLITE, tempDir, "drain-open.db", 1, LOGGER);
        SqliteAccountDao dao = new SqliteAccountDao(provider);
        dao.initializeSchema();

        UUID asyncUuid = UUID.randomUUID();
        UUID syncUuid = UUID.randomUUID();

        provider.executeAsync(() -> dao.upsert(new PlayerAccount(asyncUuid, "AsyncUser", 100L, 1L)));
        provider.drainAsyncWrites();

        assertEquals(100L, dao.findByUuid(asyncUuid).orElseThrow().getXu());

        dao.upsertBatch(List.of(new PlayerAccount(syncUuid, "SyncFlushUser", 250L, 5L)));
        assertEquals(250L, dao.findByUuid(syncUuid).orElseThrow().getXu());
    }

    @Test
    void drainAsyncWritesBlocksUntilInFlightWriteCompletesAndThrowsWithoutClosingPoolOnTimeout(@TempDir Path tempDir)
            throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        SqliteStorageProvider shortTimeoutProvider = new SqliteStorageProvider(
                tempDir.resolve("timeout.db"), 1, 50L, LOGGER
        );
        try {
            shortTimeoutProvider.executeAsync(() -> {
                started.countDown();
                try {
                    release.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            });
            assertTrue(started.await(2, TimeUnit.SECONDS));

            assertThrows(StorageException.class, shortTimeoutProvider::shutdown);
            assertFalse(((com.zaxxer.hikari.HikariDataSource) shortTimeoutProvider.dataSource()).isClosed(),
                    "DataSource must remain open if drainAsyncWrites times out");

            release.countDown();
            shortTimeoutProvider.shutdown();
            assertTrue(((com.zaxxer.hikari.HikariDataSource) shortTimeoutProvider.dataSource()).isClosed());
        } finally {
            release.countDown();
            if (!((com.zaxxer.hikari.HikariDataSource) shortTimeoutProvider.dataSource()).isClosed()) {
                shortTimeoutProvider.shutdown();
            }
        }
    }

    @Test
    void storageFactoryRejectsUnsupportedM3Dialects(@TempDir Path tempDir) throws Exception {
        provider = StorageFactory.create(StorageDialect.SQLITE, tempDir, "test.db", 1, LOGGER);
        assertEquals(StorageDialect.SQLITE, provider.dialect());

        assertThrows(UnsupportedOperationException.class,
                () -> StorageFactory.create(StorageDialect.MARIADB, tempDir, "ignored.db", 1, LOGGER));
        assertThrows(UnsupportedOperationException.class,
                () -> StorageFactory.create(StorageDialect.POSTGRESQL, tempDir, "ignored.db", 1, LOGGER));
    }
}
