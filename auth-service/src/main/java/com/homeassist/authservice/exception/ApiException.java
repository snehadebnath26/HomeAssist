package com.homeassist.authservice.exception;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final String safeMessage;

    public ApiException(HttpStatus status, String safeMessage) {
        super(safeMessage);
        this.status = status;
        this.safeMessage = safeMessage;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getSafeMessage() {
        return safeMessage;
    }
}
