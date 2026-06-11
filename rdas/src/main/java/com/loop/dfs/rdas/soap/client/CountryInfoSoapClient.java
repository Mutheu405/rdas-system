package com.loop.dfs.rdas.soap.client;

import com.loop.dfs.rdas.soap.dto.TContinent;
import com.loop.dfs.rdas.soap.dto.TCountryInfo;
import com.loop.dfs.rdas.soap.dto.TCurrency;

import java.util.List;

/**
 * Thin outbound port over the upstream CountryInfo SOAP service.
 *
 * <p>Intentionally narrow: it exposes only the three bulk operations RDAS needs to
 * materialise the full reference dataset in a handful of calls. Per-field operations
 * (CapitalCity, CountryFlag, ...) are deliberately not exposed, because calling them
 * per-country would be exactly the chatty, rate-limit-busting pattern this service exists
 * to eliminate.
 */
public interface CountryInfoSoapClient {

    /** One bulk call returning every country with capital, phone code, continent, currency, flag and languages. */
    List<TCountryInfo> fetchAllCountries();

    /** Reference list used to resolve continent codes to display names. */
    List<TContinent> fetchContinents();

    /** Reference list used to resolve currency codes to display names. */
    List<TCurrency> fetchCurrencies();
}
