package com.loop.dfs.rdas.api.error;

/**
 * Raised when a query is received but RDAS has no reference data to serve at all
 * (no in-memory snapshot, nothing in the L2 cache, and the upstream is down).
 *
 * <p>Surfaces to the client as HTTP 503 with a {@code Retry-After} header.
 */
public class ReferenceDataUnavailableException extends RuntimeException {
    public ReferenceDataUnavailableException(String message) {
        super(message);
    }
}
