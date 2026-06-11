package com.loop.dfs.rdas.api.error;

/** Raised when a country is requested by an ISO code that is not in the dataset. Surfaces as HTTP 404. */
public class CountryNotFoundException extends RuntimeException {
    public CountryNotFoundException(String isoCode) {
        super("No country found for ISO code '" + isoCode + "'");
    }
}
