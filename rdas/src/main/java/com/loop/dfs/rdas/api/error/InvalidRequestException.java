package com.loop.dfs.rdas.api.error;

/** Raised for semantically invalid request input not caught by bean validation (e.g. an unsupported sort field). Surfaces as HTTP 400. */
public class InvalidRequestException extends RuntimeException {
    public InvalidRequestException(String message) {
        super(message);
    }
}
