package com.loop.dfs.rdas.domain.model;

/**
 * A spoken language associated with a country.
 *
 * @param isoCode ISO 639 language code (e.g. {@code "en"})
 * @param name    human-readable language name (e.g. {@code "English"})
 */
public record Language(String isoCode, String name) {
}
