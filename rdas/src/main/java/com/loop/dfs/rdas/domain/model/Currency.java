package com.loop.dfs.rdas.domain.model;

/**
 * A currency reference entry.
 *
 * @param isoCode ISO 4217 currency code (e.g. {@code "KES"})
 * @param name    currency name (e.g. {@code "Kenyan Shilling"})
 */
public record Currency(String isoCode, String name) {
}
