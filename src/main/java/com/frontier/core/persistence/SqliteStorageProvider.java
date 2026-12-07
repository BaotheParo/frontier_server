package com.frontier.core.persistence;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * SQLite {@link StorageProvider} backed by HikariCP in WAL mode and a dedicated async write executor.
 */
public final class SqliteStorageProvider implements StorageProvider {

    private static final long DEFAULT_DRAIN_TIMEOUT_MILLIS = TimeUnit.SECONDS.toMillis(30);

    private final HikariDataSource dataSource;
    private final ExecutorService writeExecutor;
    private final long drainTimeoutMillis;
    private final Logger logger;

    public SqliteStorageProvider(Path dbPath, int poolSize, Logger logger) throws SQLException, IOException {
        this(dbPath, poolSize, DEFAULT_DRAIN_TIMEOUT_MILLIS, logger);
    }

    SqliteStorageProvider(Path dbPath, int poolSize, long drainTimeoutMillis, Logger logger)
            throws SQLException, IOException {
        this.drainTimeoutMillis = Math.max(1L, drainTimeoutMillis);
        this.logger = logger;
        Path parent = dbPath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        HikariConfig hikari = new HikariConfig();
        hikari.setPoolName("frontier-sqlite-pool");
        hikari.setJdbcUrl("jdbc:sqlite:" + dbPath.toAbsolutePath());
        hikari.setMaximumPoolSize(Math.max(1, poolSize));
        hikari.setConnectionTestQuery("SELECT 1");
        hikari.addDataSourceProperty("journal_mode", "WAL");
        hikari.addDataSourceProperty("synchronous", "NORMAL");
        hikari.addDataSourceProperty("busy_timeout", "5000");

        this.dataSource = new HikariDataSource(hikari);
        this.writeExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "frontier-db-writer");
            t.setDaemon(true);
            return t;
        });

        initCoreSchema();
    }

    private void initCoreSchema() throws SQLException {
        String[] ddl = {
                """
                CREATE TABLE IF NOT EXISTS traits (
                    uuid TEXT PRIMARY KEY,
                    trait_id TEXT NOT NULL,
                    last_changed_at INTEGER NOT NULL
                );
                """,
                """
                CREATE TABLE IF NOT EXISTS orders (
                    order_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    buyer_uuid TEXT NOT NULL,
                    item_id TEXT NOT NULL,
                    unit_price INTEGER NOT NULL,
                    remaining_qty INTEGER NOT NULL,
                    escrow_balance INTEGER NOT NULL,
                    created_at INTEGER NOT NULL
                );
                """,
                """
                CREATE TABLE IF NOT EXISTS stats (
                    uuid TEXT PRIMARY KEY,
                    relics_extracted INTEGER NOT NULL DEFAULT 0,
                    downed_count INTEGER NOT NULL DEFAULT 0,
                    revives_given INTEGER NOT NULL DEFAULT 0,
                    agony_enabled INTEGER NOT NULL DEFAULT 0
                );
                """,
                """
                CREATE TABLE IF NOT EXISTS seasons (
                    season_id INTEGER PRIMARY KEY,
                    beacon_energy INTEGER NOT NULL DEFAULT 0,
                    lich_defeated INTEGER NOT NULL DEFAULT 0,
                    started_at INTEGER NOT NULL
                );
                """,
                """
                CREATE TABLE IF NOT EXISTS terrain_snapshots (
                    snapshot_id TEXT PRIMARY KEY,
                    world_name TEXT NOT NULL,
                    compressed_blob BLOB NOT NULL,
                    expires_at INTEGER NOT NULL
                );
                """
        };

        try (Connection conn = dataSource.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA journal_mode=WAL;");
            for (String sql : ddl) {
                stmt.execute(sql);
            }
        }
    }

    @Override
    public StorageDialect dialect() {
        return StorageDialect.SQLITE;
    }

    @Override
    public DataSource dataSource() {
        return dataSource;
    }

    @Override
    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    @Override
    public void executeAsync(Runnable task) {
        writeExecutor.submit(() -> {
            try {
                task.run();
            } catch (Throwable ex) {
                logger.severe("Async DB write failed: " + ex.getMessage());
            }
        });
    }

    @Override
    public void drainAsyncWrites() {
        if (writeExecutor.isTerminated()) {
            return;
        }
        writeExecutor.shutdown();
        try {
            if (!writeExecutor.awaitTermination(drainTimeoutMillis, TimeUnit.MILLISECONDS)) {
                throw new StorageException(
                        "Async DB write executor did not terminate within " + drainTimeoutMillis + "ms"
                );
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            if (!writeExecutor.isTerminated()) {
                throw new StorageException("Interrupted while draining async DB writes", ex);
            }
        }
    }

    @Override
    public void shutdown() {
        drainAsyncWrites();
        if (!writeExecutor.isTerminated()) {
            throw new StorageException("Cannot close DataSource while async DB writes are still active");
        }
        if (!dataSource.isClosed()) {
            dataSource.close();
        }
    }
}
