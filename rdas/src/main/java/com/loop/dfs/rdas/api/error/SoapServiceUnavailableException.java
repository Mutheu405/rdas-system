package com.loop.dfs.rdas.api.error;

/**
 * Raised when the upstream CountryInfo SOAP service cannot be reached or returns
 * an error, after retries and circuit-breaker handling have been exhausted.
 *
 * <p>This is an <em>infrastructure</em> failure. It does not necessarily reach the
 * client: if a cached snapshot exists, RDAS keeps serving it (stale) and this
 * exception is confined to the refresh path.
 */
public class SoapServiceUnavailableException extends RuntimeException {
    public SoapServiceUnavailableException(String operation, Throwable cause) {
        super("Upstream CountryInfo SOAP operation failed: " + operation, cause);
    }
}
