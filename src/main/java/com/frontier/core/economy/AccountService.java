package com.frontier.core.economy;

import com.frontier.core.config.FrontierConfig;
import com.frontier.core.persistence.AccountDao;
import com.frontier.core.persistence.StorageException;
import com.frontier.core.persistence.StorageProvider;
import org.bukkit.Bukkit;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Thread-safe currency & Glory service backed by RAM {@link ConcurrentHashMap} and a decoupled {@link AccountDao}.
 * All balance mutations must execute on the Primary Server Thread to prevent race/dupe bugs.
 */
public final class AccountService {

    private final AccountDao accountDao;
    private final Consumer<Runnable> asyncExecutor;
    private final FrontierConfig config;
    private final Logger logger;
    private final BooleanSupplier primaryThreadCheck;
    private final ConcurrentHashMap<UUID, PlayerAccount> cache = new ConcurrentHashMap<>();

    public AccountService(
            AccountDao accountDao,
            StorageProvider storageProvider,
            FrontierConfig config,
            Logger logger
    ) {
        this(
                accountDao,
                Objects.requireNonNull(storageProvider, "storageProvider must not be null")::executeAsync,
                config,
                logger,
                Bukkit::isPrimaryThread
        );
    }

    public AccountService(
            AccountDao accountDao,
            Consumer<Runnable> asyncExecutor,
            FrontierConfig config,
            Logger logger,
            BooleanSupplier primaryThreadCheck
    ) {
        this.accountDao = Objects.requireNonNull(accountDao, "accountDao must not be null");
        this.asyncExecutor = Objects.requireNonNull(asyncExecutor, "asyncExecutor must not be null");
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.logger = Objects.requireNonNull(logger, "logger must not be null");
        this.primaryThreadCheck = Objects.requireNonNull(primaryThreadCheck, "primaryThreadCheck must not be null");
    }

    public PlayerAccount getOrLoad(UUID uuid, String username) {
        String resolvedName = resolveName(uuid, username);
        PlayerAccount cached = cache.get(uuid);
        if (cached != null) {
            if (username != null && !username.isBlank()) {
                cached.setUsername(username);
            }
            return cached;
        }

        Optional<PlayerAccount> existing = accountDao.findByUuid(uuid);

        PlayerAccount loaded = existing.orElseGet(() ->
                new PlayerAccount(uuid, resolvedName, config.startingXu(), config.startingGlory()));
        boolean isNew = existing.isEmpty();

        return cache.compute(uuid, (ignored, current) -> {
            if (current != null) {
                if (username != null && !username.isBlank()) {
                    current.setUsername(username);
                }
                return current;
            }
            if (username != null && !username.isBlank()) {
                loaded.setUsername(username);
            }
            if (isNew) {
                persistAsync(snapshotOf(loaded));
            }
            return loaded;
        });
    }

    /** Loads an account on AsyncPlayerPreLoginEvent's async thread and never replaces a cached account. */
    public void preload(UUID uuid, String username) {
        if (primaryThreadCheck.getAsBoolean()) {
            throw new IllegalStateException("AccountService.preload must run off the Primary Server Thread");
        }
        if (cache.containsKey(uuid)) {
            return;
        }

        Optional<PlayerAccount> loaded = accountDao.findByUuid(uuid);

        boolean created = loaded.isEmpty();
        PlayerAccount candidate = loaded.orElseGet(() ->
                new PlayerAccount(uuid, resolveName(uuid, username), config.startingXu(), config.startingGlory()));

        cache.compute(uuid, (ignored, existing) -> {
            if (existing != null) {
                return existing;
            }
            if (created) {
                persistAsync(snapshotOf(candidate));
            }
            return candidate;
        });
    }

    public boolean isCached(UUID uuid) {
        return cache.containsKey(uuid);
    }

    public long getXu(UUID uuid) {
        PlayerAccount acc = cache.get(uuid);
        return acc == null ? 0L : acc.getXu();
    }

    public long getGlory(UUID uuid) {
        PlayerAccount acc = cache.get(uuid);
        return acc == null ? 0L : acc.getGlory();
    }

    public void depositXu(UUID uuid, String username, long amount) {
        requirePrimaryThread("depositXu");
        if (amount <= 0) {
            return;
        }
        PlayerAccount acc = getOrLoad(uuid, username);
        acc.depositXu(amount);
        persistAsync(snapshotOf(acc));
    }

    public boolean withdrawXu(UUID uuid, String username, long amount) {
        requirePrimaryThread("withdrawXu");
        if (amount <= 0) {
            return true;
        }
        PlayerAccount cached = cache.get(uuid);
        if (cached != null) {
            boolean success = cached.withdrawXu(amount);
            if (success) {
                persistAsync(snapshotOf(cached));
            }
            return success;
        }

        Optional<PlayerAccount> existing = accountDao.findByUuid(uuid);
        if (existing.isEmpty()) {
            if (config.startingXu() < amount) {
                return false;
            }
            PlayerAccount created = new PlayerAccount(
                    uuid, resolveName(uuid, username), config.startingXu(), config.startingGlory());
            created.withdrawXu(amount);
            cache.put(uuid, created);
            persistAsync(snapshotOf(created));
            return true;
        }

        PlayerAccount loaded = existing.get();
        if (username != null && !username.isBlank()) {
            loaded.setUsername(username);
        }
        if (loaded.getXu() < amount) {
            return false;
        }
        loaded.withdrawXu(amount);
        cache.put(uuid, loaded);
        persistAsync(snapshotOf(loaded));
        return true;
    }

    public void addGlory(UUID uuid, String username, long amount) {
        requirePrimaryThread("addGlory");
        if (amount <= 0) {
            return;
        }
        PlayerAccount acc = getOrLoad(uuid, username);
        acc.addGlory(amount);
        persistAsync(snapshotOf(acc));
    }

    public void flushAllSync() {
        if (cache.isEmpty()) {
            return;
        }
        accountDao.upsertBatch(cache.values());
    }

    private void persistAsync(PlayerAccount snapshot) {
        asyncExecutor.accept(() -> {
            try {
                accountDao.upsert(snapshot);
            } catch (StorageException ex) {
                logger.severe("Failed to persist account " + snapshot.getUuid() + ": " + ex.getMessage());
            }
        });
    }

    private void requirePrimaryThread(String operation) {
        if (!primaryThreadCheck.getAsBoolean()) {
            throw new IllegalStateException("AccountService." + operation + " must run on Primary Server Thread");
        }
    }

    private static PlayerAccount snapshotOf(PlayerAccount account) {
        return new PlayerAccount(account.getUuid(), account.getUsername(), account.getXu(), account.getGlory());
    }

    private static String resolveName(UUID uuid, String username) {
        return username == null || username.isBlank() ? uuid.toString() : username;
    }
}
