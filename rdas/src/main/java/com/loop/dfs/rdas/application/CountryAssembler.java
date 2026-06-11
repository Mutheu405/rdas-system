package com.loop.dfs.rdas.application;

import com.loop.dfs.rdas.domain.model.Continent;
import com.loop.dfs.rdas.domain.model.Country;
import com.loop.dfs.rdas.domain.model.Currency;
import com.loop.dfs.rdas.domain.model.Language;
import com.loop.dfs.rdas.domain.model.ReferenceDataSnapshot;
import com.loop.dfs.rdas.soap.dto.TContinent;
import com.loop.dfs.rdas.soap.dto.TCountryInfo;
import com.loop.dfs.rdas.soap.dto.TCurrency;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Translates raw upstream SOAP DTOs into the aggregated, enriched domain snapshot.
 *
 * <p>Enrichment resolves the continent code and currency code carried on each
 * country into human-readable names using the continent/currency reference lists,
 * so consumers never have to make a second lookup.
 */
@Component
public class CountryAssembler {

    public ReferenceDataSnapshot assemble(List<TCountryInfo> rawCountries,
                                          List<TContinent> rawContinents,
                                          List<TCurrency> rawCurrencies) {
        Map<String, String> continentNames = rawContinents.stream()
                .filter(c -> c.getCode() != null)
                .collect(Collectors.toMap(c -> c.getCode().toUpperCase(), TContinent::getName, (a, b) -> a));
        Map<String, String> currencyNames = rawCurrencies.stream()
                .filter(c -> c.getIsoCode() != null)
                .collect(Collectors.toMap(c -> c.getIsoCode().toUpperCase(), TCurrency::getName, (a, b) -> a));

        List<Country> countries = rawCountries.stream()
                .filter(c -> c.getIsoCode() != null && !c.getIsoCode().isBlank())
                .map(c -> toCountry(c, continentNames, currencyNames))
                .toList();

        List<Continent> continents = rawContinents.stream()
                .map(c -> new Continent(c.getCode(), c.getName()))
                .toList();
        List<Currency> currencies = rawCurrencies.stream()
                .map(c -> new Currency(c.getIsoCode(), c.getName()))
                .toList();

        return new ReferenceDataSnapshot(countries, continents, currencies, Instant.now());
    }

    private Country toCountry(TCountryInfo c,
                              Map<String, String> continentNames,
                              Map<String, String> currencyNames) {
        List<Language> languages = Optional.ofNullable(c.getLanguages()).orElseGet(List::of).stream()
                .map(l -> new Language(l.getIsoCode(), l.getName()))
                .toList();
        return new Country(
                c.getIsoCode(),
                c.getName(),
                c.getCapitalCity(),
                c.getPhoneCode(),
                c.getContinentCode(),
                resolve(continentNames, c.getContinentCode()),
                c.getCurrencyIsoCode(),
                resolve(currencyNames, c.getCurrencyIsoCode()),
                languages,
                c.getCountryFlag());
    }

    private static String resolve(Map<String, String> names, String code) {
        return code == null ? null : names.getOrDefault(code.toUpperCase(), null);
    }
}
