package com.loop.dfs.rdas.api;

import com.loop.dfs.rdas.api.dto.ContinentResponse;
import com.loop.dfs.rdas.api.dto.CountryDetailResponse;
import com.loop.dfs.rdas.api.dto.CountrySummaryResponse;
import com.loop.dfs.rdas.api.dto.CurrencyResponse;
import com.loop.dfs.rdas.api.dto.LanguageResponse;
import com.loop.dfs.rdas.domain.model.Continent;
import com.loop.dfs.rdas.domain.model.Country;
import com.loop.dfs.rdas.domain.model.Currency;
import com.loop.dfs.rdas.domain.model.Language;
import org.springframework.stereotype.Component;

/** Maps domain models to API response DTOs, keeping the wire contract decoupled from the domain. */
@Component
public class CountryMapper {

    public CountrySummaryResponse toSummary(Country c) {
        return new CountrySummaryResponse(c.isoCode(), c.name(), c.capitalCity(),
                c.continentName(), c.currencyCode(), c.flagUrl());
    }

    public CountryDetailResponse toDetail(Country c) {
        return new CountryDetailResponse(c.isoCode(), c.name(), c.capitalCity(), c.phoneCode(),
                c.continentCode(), c.continentName(), c.currencyCode(), c.currencyName(),
                c.languages().stream().map(this::toLanguage).toList(), c.flagUrl());
    }

    public LanguageResponse toLanguage(Language l) {
        return new LanguageResponse(l.isoCode(), l.name());
    }

    public ContinentResponse toContinent(Continent c) {
        return new ContinentResponse(c.code(), c.name());
    }

    public CurrencyResponse toCurrency(Currency c) {
        return new CurrencyResponse(c.isoCode(), c.name());
    }
}
