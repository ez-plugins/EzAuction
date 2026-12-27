package com.skyblockexp.ezauction.storage;

/** Reading or writing stored auction data failed, so the data must not be treated as saved or loaded. */
public class StorageException extends RuntimeException {

    public StorageException(String message) {
        super(message);
    }

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
