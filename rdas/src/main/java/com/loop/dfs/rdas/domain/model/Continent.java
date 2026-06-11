package com.loop.dfs.rdas.domain.model;

/**
 * A continent reference entry.
 *
 * @param code continent code (e.g. {@code "AF"})
 * @param name continent name (e.g. {@code "Africa"})
 */
public record Continent(String code, String name) {
}
