package com.frontier.core.economy;

import com.frontier.core.config.FrontierConfig;
import com.frontier.core.persistence.AccountDao;
import com.frontier.core.persistence.StorageException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccountServiceTest {

    private static final Logger LOGGER = Logger.getLogger(AccountServiceTest.class.getName());

    private static FrontierConfig defaultConfig() {
        return new FrontierConfig("world", 0, 0, 350, 900, 1600,
                "test.db", 1, 500L, 0L, "", "", "", "23:30");
    }

    @Test
    void primaryThreadGuardRejectsOffThreadMutations() {
        InMemoryAccountDao dao = new InMemoryAccountDao();
        AtomicBoolean primaryThread = new AtomicBoolean(false);
        AccountService service = new AccountService(dao, Runnable::run, defaultConfig(), LOGGER, primaryThread::get);
        UUID uuid = UUID.randomUUID();

        assertThrows(IllegalStateException.class, () -> service.depositXu(uuid, "Steve", 100L));
        assertThrows(IllegalStateException.class, () -> service.withdrawXu(uuid, "Steve", 50L));
        assertThrows(IllegalStateException.class, () -> service.addGlory(uuid, "Steve", 10L));
        assertTrue(dao.upserts.isEmpty());
    }

    @Test
    void mutationsUpdateCacheSynchronouslyAndScheduleAsyncWritesOnValidChanges() {
        InMemoryAccountDao dao = new InMemoryAccountDao();
        List<Runnable> queuedWrites = new ArrayList<>();
        AtomicBoolean primaryThread = new AtomicBoolean(true);
        AccountService service = new AccountService(dao, queuedWrites::add, defaultConfig(), LOGGER, primaryThread::get);

        UUID uuid = UUID.randomUUID();
        service.depositXu(uuid, "Alex", 250L);
        assertEquals(750L, service.getXu(uuid));
        assertEquals(2, queuedWrites.size()); // initial create + deposit

        assertFalse(service.withdrawXu(uuid, "Alex", 1000L));
        assertEquals(750L, service.getXu(uuid));
        assertEquals(2, queuedWrites.size()); // failed withdraw schedules no write

        assertTrue(service.withdrawXu(uuid, "Alex", 300L));
        assertEquals(450L, service.getXu(uuid));
        assertEquals(3, queuedWrites.size());

        service.addGlory(uuid, "Alex", 40L);
        assertEquals(40L, service.getGlory(uuid));
        assertEquals(4, queuedWrites.size());

        queuedWrites.forEach(Runnable::run);
        PlayerAccount persisted = dao.findByUuid(uuid).orElseThrow();
        assertEquals(450L, persisted.getXu());
        assertEquals(40L, persisted.getGlory());
    }

    @Test
    void preloadAndGetOrLoadHitDaoOnceThenServeFromCache() {
        InMemoryAccountDao dao = new InMemoryAccountDao();
        UUID uuid = UUID.randomUUID();
        dao.seed(new PlayerAccount(uuid, "LoadedUser", 1200L, 55L));

        AtomicBoolean primaryThread = new AtomicBoolean(false);
        AccountService service = new AccountService(dao, Runnable::run, defaultConfig(), LOGGER, primaryThread::get);

        service.preload(uuid, "LoadedUser");
        assertEquals(1, dao.findCalls);
        assertEquals(1200L, service.getXu(uuid));
        assertEquals(55L, service.getGlory(uuid));

        primaryThread.set(true);
        PlayerAccount cached = service.getOrLoad(uuid, "LoadedUserRenamed");
        assertEquals(1, dao.findCalls);
        assertEquals("LoadedUserRenamed", cached.getUsername());
        assertEquals(1200L, cached.getXu());
    }

    @Test
    void flushAllSyncPersistsAllCachedAccountsViaUpsertBatch() {
        InMemoryAccountDao dao = new InMemoryAccountDao();
        AtomicBoolean primaryThread = new AtomicBoolean(true);
        AccountService service = new AccountService(dao, r -> {}, defaultConfig(), LOGGER, primaryThread::get);

        UUID u1 = UUID.randomUUID();
        UUID u2 = UUID.randomUUID();
        service.depositXu(u1, "PlayerOne", 100L);
        service.addGlory(u2, "PlayerTwo", 25L);

        assertEquals(0, dao.batchCalls);
        service.flushAllSync();
        assertEquals(1, dao.batchCalls);
        assertEquals(600L, dao.findByUuid(u1).orElseThrow().getXu());
        assertEquals(25L, dao.findByUuid(u2).orElseThrow().getGlory());
    }

    @Test
    void nonPositiveMutationsDoNotChangeBalancesOrScheduleWrites() {
        InMemoryAccountDao dao = new InMemoryAccountDao();
        List<Runnable> queuedWrites = new ArrayList<>();
        AccountService service = new AccountService(dao, queuedWrites::add, defaultConfig(), LOGGER,
                () -> true);
        UUID uuid = UUID.randomUUID();
        service.depositXu(uuid, "Player", 10L);
        int scheduledBefore = queuedWrites.size();
        long xuBefore = service.getXu(uuid);
        long gloryBefore = service.getGlory(uuid);

        service.depositXu(uuid, "Player", 0L);
        service.depositXu(uuid, "Player", -1L);
        assertTrue(service.withdrawXu(uuid, "Player", 0L));
        assertTrue(service.withdrawXu(uuid, "Player", -1L));
        service.addGlory(uuid, "Player", 0L);
        service.addGlory(uuid, "Player", -1L);

        assertEquals(xuBefore, service.getXu(uuid));
        assertEquals(gloryBefore, service.getGlory(uuid));
        assertEquals(scheduledBefore, queuedWrites.size());
    }

    @Test
    void emptyFlushIsNoOpAndUncachedGetOrLoadPerformsSynchronousDaoRead() {
        InMemoryAccountDao dao = new InMemoryAccountDao();
        AccountService service = new AccountService(dao, Runnable::run, defaultConfig(), LOGGER, () -> true);

        service.flushAllSync();
        assertEquals(0, dao.batchCalls);
        assertEquals(0, dao.findCalls);

        service.getOrLoad(UUID.randomUUID(), "Uncached");
        assertEquals(1, dao.findCalls,
                "uncached getOrLoad synchronously calls AccountDao.findByUuid on the caller thread");
    }

    @Test
    void failedWithdrawForUncachedAccountDoesNotCreateCacheEntryOrScheduleWrite() {
        InMemoryAccountDao dao = new InMemoryAccountDao();
        List<Runnable> queuedWrites = new ArrayList<>();
        AccountService service = new AccountService(dao, queuedWrites::add, defaultConfig(), LOGGER, () -> true);
        UUID uuid = UUID.randomUUID();

        assertFalse(service.withdrawXu(uuid, "Unknown", 1000L));
        assertEquals(0L, service.getXu(uuid));
        assertTrue(queuedWrites.isEmpty());
    }

    @Test
    void daoReadFailureIsNotReplacedWithAndPersistedAsStartingBalance() {
        InMemoryAccountDao dao = new InMemoryAccountDao();
        dao.findFailure = new StorageException("simulated read failure");
        List<Runnable> queuedWrites = new ArrayList<>();
        AccountService service = new AccountService(dao, queuedWrites::add, defaultConfig(), LOGGER, () -> true);

        assertThrows(StorageException.class, () -> service.getOrLoad(UUID.randomUUID(), "Existing"));
        assertTrue(queuedWrites.isEmpty());
    }

    @Test
    void serviceRejectsXuAndGloryOverflowWithoutChangingCache() {
        FrontierConfig maxStartingBalance = new FrontierConfig("world", 0, 0, 350, 900, 1600,
                "test.db", 1, Long.MAX_VALUE, Long.MAX_VALUE, "", "", "", "23:30");
        InMemoryAccountDao dao = new InMemoryAccountDao();
        AccountService service = new AccountService(dao, r -> {}, maxStartingBalance, LOGGER, () -> true);
        UUID uuid = UUID.randomUUID();

        assertThrows(ArithmeticException.class, () -> service.depositXu(uuid, "Max", 1L));
        assertThrows(ArithmeticException.class, () -> service.addGlory(uuid, "Max", 1L));
        assertEquals(Long.MAX_VALUE, service.getXu(uuid));
        assertEquals(Long.MAX_VALUE, service.getGlory(uuid));
    }

    @Test
    void flushAllSyncPropagatesStorageExceptionOnBatchFailure() {
        InMemoryAccountDao dao = new InMemoryAccountDao();
        dao.batchFailure = new StorageException("simulated batch failure");
        AccountService service = new AccountService(dao, r -> {}, defaultConfig(), LOGGER, () -> true);
        service.depositXu(UUID.randomUUID(), "Player", 10L);

        assertThrows(StorageException.class, service::flushAllSync);
    }

    private static final class InMemoryAccountDao implements AccountDao {
        private final Map<UUID, PlayerAccount> store = new HashMap<>();
        private final List<PlayerAccount> upserts = new ArrayList<>();
        private int findCalls;
        private int batchCalls;
        private StorageException findFailure;
        private StorageException batchFailure;

        void seed(PlayerAccount account) {
            store.put(account.getUuid(), copy(account));
        }

        @Override
        public void initializeSchema() {
        }

        @Override
        public Optional<PlayerAccount> findByUuid(UUID uuid) {
            findCalls++;
            if (findFailure != null) {
                throw findFailure;
            }
            return Optional.ofNullable(store.get(uuid)).map(InMemoryAccountDao::copy);
        }

        @Override
        public void upsert(PlayerAccount account) {
            PlayerAccount copy = copy(account);
            upserts.add(copy);
            store.put(copy.getUuid(), copy);
        }

        @Override
        public void upsertBatch(Collection<PlayerAccount> accounts) {
            batchCalls++;
            if (batchFailure != null) {
                throw batchFailure;
            }
            for (PlayerAccount account : accounts) {
                upsert(account);
            }
        }

        private static PlayerAccount copy(PlayerAccount account) {
            return new PlayerAccount(account.getUuid(), account.getUsername(), account.getXu(), account.getGlory());
        }
    }
}
