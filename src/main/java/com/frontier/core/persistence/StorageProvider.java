package com.frontier.core.persistence;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Dialect-neutral storage provider exposing pooled connections and an async write executor.
 */
public interface StorageProvider {

    StorageDialect dialect();

    DataSource dataSource();

    Connection getConnection() throws SQLException;

    void executeAsync(Runnable task);

    void drainAsyncWrites();

    void shutdown();
}
