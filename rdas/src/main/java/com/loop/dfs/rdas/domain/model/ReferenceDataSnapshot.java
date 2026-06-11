package com.loop.dfs.rdas.domain.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * An immutable, point-in-time materialisation of the entire reference dataset.
 *
 * <p>This snapshot is the single in-memory read model that every query endpoint
 * is served from. Building it requires a small, bounded number of upstream SOAP
 * calls (see {@code ReferenceDataRefreshService}); once built it is queried
 * entirely in-process, which is what keeps SOAP traffic flat regardless of
 * inbound request volume.
 *
 * <p>The snapshot pre-computes lookup indexes (by ISO code) so that detail and
 * currency-peer queries are O(1) rather than full scans.
 */
public final class ReferenceDataSnapshot {

    private final List<Country> countries;
    private final List<Continent> continents;
    private final List<Currency> currencies;
    private final Instant generatedAt;

    // Derived indexes (not serialised; rebuilt on construction).
    private final transient Map<String, Country> byIsoCode;

    @JsonCreator
    public ReferenceDataSnapshot(
            @JsonProperty("countries") List<Country> countries,
            @JsonProperty("continents") List<Continent> continents,
            @JsonProperty("currencies") List<Currency> currencies,
            @JsonProperty("generatedAt") Instant generatedAt) {
        this.countries = countries == null ? List.of() : List.copyOf(countries);
        this.continents = continents == null ? List.of() : List.copyOf(continents);
        this.currencies = currencies == null ? List.of() : List.copyOf(currencies);
        this.generatedAt = generatedAt == null ? Instant.now() : generatedAt;
        this.byIsoCode = this.countries.stream()
                .collect(Collectors.toUnmodifiableMap(
                        c -> c.isoCode().toUpperCase(),
                        Function.identity(),
                        (a, b) -> a));
    }

    public static ReferenceDataSnapshot empty() {
        return new ReferenceDataSnapshot(List.of(), List.of(), List.of(), Instant.EPOCH);
    }

    public List<Country> countries() {
        return countries;
    }

    public List<Continent> continents() {
        return continents;
    }

    public List<Currency> currencies() {
        return currencies;
    }

    public Instant generatedAt() {
        return generatedAt;
    }

    public boolean isEmpty() {
        return countries.isEmpty();
    }

    public Optional<Country> findByIsoCode(String isoCode) {
        if (isoCode == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(byIsoCode.get(isoCode.toUpperCase()));
    }
}
