package com.frontier.core.persistence;

import com.frontier.core.economy.PlayerAccount;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Dialect-agnostic repository contract for player account persistence.
 */
public interface AccountDao {

    void initializeSchema();

    Optional<PlayerAccount> findByUuid(UUID uuid);

    void upsert(PlayerAccount account);

    void upsertBatch(Collection<PlayerAccount> accounts);
}
