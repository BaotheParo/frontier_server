package com.frontier.core.persistence;

import com.frontier.core.economy.PlayerAccount;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * SQLite implementation of {@link AccountDao} using {@link StorageProvider}.
 */
public final class SqliteAccountDao implements AccountDao {

    private static final String CREATE_TABLE_SQL = """
            CREATE TABLE IF NOT EXISTS accounts (
                uuid TEXT PRIMARY KEY,
                username TEXT NOT NULL,
                xu INTEGER NOT NULL DEFAULT 0,
                glory INTEGER NOT NULL DEFAULT 0,
                updated_at INTEGER NOT NULL
            );
            """;

    private static final String SELECT_BY_UUID_SQL =
            "SELECT username, xu, glory FROM accounts WHERE uuid = ?";

    private static final String UPSERT_SQL = """
            INSERT INTO accounts (uuid, username, xu, glory, updated_at)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT(uuid) DO UPDATE SET
                username = excluded.username,
                xu = excluded.xu,
                glory = excluded.glory,
                updated_at = excluded.updated_at;
            """;

    private final StorageProvider provider;

    public SqliteAccountDao(StorageProvider provider) {
        this.provider = Objects.requireNonNull(provider, "provider must not be null");
        if (provider.dialect() != StorageDialect.SQLITE) {
            throw new IllegalArgumentException(
                    "SqliteAccountDao requires SQLITE dialect, got " + provider.dialect()
            );
        }
    }

    @Override
    public void initializeSchema() {
        try (Connection conn = provider.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute(CREATE_TABLE_SQL);
        } catch (SQLException ex) {
            throw new StorageException("Failed to initialize accounts schema", ex);
        }
    }

    @Override
    public Optional<PlayerAccount> findByUuid(UUID uuid) {
        Objects.requireNonNull(uuid, "uuid must not be null");
        try (Connection conn = provider.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_BY_UUID_SQL)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new PlayerAccount(
                            uuid,
                            rs.getString("username"),
                            rs.getLong("xu"),
                            rs.getLong("glory")
                    ));
                }
                return Optional.empty();
            }
        } catch (SQLException ex) {
            throw new StorageException("Failed to find account for " + uuid, ex);
        }
    }

    @Override
    public void upsert(PlayerAccount account) {
        Objects.requireNonNull(account, "account must not be null");
        try (Connection conn = provider.getConnection();
             PreparedStatement ps = conn.prepareStatement(UPSERT_SQL)) {
            bindAccount(ps, account, System.currentTimeMillis());
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new StorageException("Failed to upsert account " + account.getUuid(), ex);
        }
    }

    @Override
    public void upsertBatch(Collection<PlayerAccount> accounts) {
        Objects.requireNonNull(accounts, "accounts must not be null");
        if (accounts.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        try (Connection conn = provider.getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(UPSERT_SQL)) {
                for (PlayerAccount account : accounts) {
                    Objects.requireNonNull(account, "account element must not be null");
                    bindAccount(ps, account, now);
                    ps.addBatch();
                }
                ps.executeBatch();
                conn.commit();
            } catch (SQLException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            } finally {
                conn.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException ex) {
            throw new StorageException("Failed to batch upsert " + accounts.size() + " accounts", ex);
        }
    }

    private static void bindAccount(PreparedStatement ps, PlayerAccount account, long updatedAt) throws SQLException {
        ps.setString(1, account.getUuid().toString());
        ps.setString(2, account.getUsername());
        ps.setLong(3, account.getXu());
        ps.setLong(4, account.getGlory());
        ps.setLong(5, updatedAt);
    }
}
