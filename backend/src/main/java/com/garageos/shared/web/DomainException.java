package com.garageos.shared.web;

import org.springframework.http.HttpStatus;

public class DomainException extends RuntimeException {

    private final HttpStatus status;
    private final String title;

    public DomainException(HttpStatus status, String title, String message) {
        super(message);
        this.status = status;
        this.title = title;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getTitle() {
        return title;
    }

    public static DomainException notFound(String message) {
        return new DomainException(HttpStatus.NOT_FOUND, "Resource Not Found", message);
    }

    public static DomainException conflict(String message) {
        return new DomainException(HttpStatus.CONFLICT, "Conflict", message);
    }

    public static DomainException forbidden(String message) {
        return new DomainException(HttpStatus.FORBIDDEN, "Access Denied", message);
    }

    public static DomainException unauthorized(String message) {
        return new DomainException(HttpStatus.UNAUTHORIZED, "Unauthorized", message);
    }

    public static DomainException badRequest(String message) {
        return new DomainException(HttpStatus.BAD_REQUEST, "Bad Request", message);
    }
}
