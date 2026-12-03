package com.cfc.system.platform.files.api;

import org.springframework.http.HttpStatus;

public class PlatformStorageException extends RuntimeException {

    private final HttpStatus status;

    private PlatformStorageException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }

    public static PlatformStorageException badRequest(String message) {
        return new PlatformStorageException(HttpStatus.BAD_REQUEST, message);
    }

    public static PlatformStorageException forbidden(String message) {
        return new PlatformStorageException(HttpStatus.FORBIDDEN, message);
    }

    public static PlatformStorageException conflict(String message) {
        return new PlatformStorageException(HttpStatus.CONFLICT, message);
    }
}
