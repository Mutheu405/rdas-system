package com.loop.dfs.rdas.application;

/**
 * Normalised, validated search filters. Any field may be {@code null} (meaning
 * "no filter on this dimension"). Matching is case-insensitive throughout.
 *
 * @param name      partial, case-insensitive match against country name
 * @param continent exact match against continent code or continent name
 * @param currency  exact match against currency ISO code
 * @param language  match against any of the country's language codes or names
 */
public record CountrySearchCriteria(String name, String continent, String currency, String language) {

    public boolean isEmpty() {
        return name == null && continent == null && currency == null && language == null;
    }
}
