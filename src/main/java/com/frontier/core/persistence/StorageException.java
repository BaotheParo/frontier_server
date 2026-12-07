package com.frontier.core.persistence;

/**
 * Unchecked persistence exception wrapping SQL or storage-layer failures so service code
 * remains decoupled from {@code java.sql.*}.
 */
public final class StorageException extends RuntimeException {

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }

    public StorageException(String message) {
        super(message);
    }
}
