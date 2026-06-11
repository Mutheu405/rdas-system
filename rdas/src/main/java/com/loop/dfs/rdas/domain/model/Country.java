package com.loop.dfs.rdas.domain.model;

import java.util.List;

/**
 * Fully-aggregated, immutable view of a single country, assembled from the
 * upstream SOAP service and enriched with resolved continent and currency names.
 *
 * <p>This is the canonical domain representation served by RDAS. Instances are
 * immutable and safe to share across threads and cache layers.
 */
public record Country(
        String isoCode,
        String name,
        String capitalCity,
        String phoneCode,
        String continentCode,
        String continentName,
        String currencyCode,
        String currencyName,
        List<Language> languages,
        String flagUrl
) {
    public Country {
        languages = languages == null ? List.of() : List.copyOf(languages);
    }
}
