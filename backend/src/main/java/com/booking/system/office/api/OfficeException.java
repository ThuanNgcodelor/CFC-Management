package com.booking.system.office.api;

import org.springframework.http.HttpStatus;

public class OfficeException extends RuntimeException {

    private final HttpStatus status;

    private OfficeException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }

    public static OfficeException badRequest(String message) {
        return new OfficeException(HttpStatus.BAD_REQUEST, message);
    }

    public static OfficeException forbidden(String message) {
        return new OfficeException(HttpStatus.FORBIDDEN, message);
    }

    public static OfficeException notFound(String message) {
        return new OfficeException(HttpStatus.NOT_FOUND, message);
    }

    public static OfficeException conflict(String message) {
        return new OfficeException(HttpStatus.CONFLICT, message);
    }
}
