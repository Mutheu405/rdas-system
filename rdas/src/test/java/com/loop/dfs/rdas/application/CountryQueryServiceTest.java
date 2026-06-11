package com.loop.dfs.rdas.application;

import com.loop.dfs.rdas.api.error.CountryNotFoundException;
import com.loop.dfs.rdas.api.error.InvalidRequestException;
import com.loop.dfs.rdas.api.error.ReferenceDataUnavailableException;
import com.loop.dfs.rdas.domain.model.Continent;
import com.loop.dfs.rdas.domain.model.Country;
import com.loop.dfs.rdas.domain.model.Currency;
import com.loop.dfs.rdas.domain.model.Language;
import com.loop.dfs.rdas.domain.model.ReferenceDataSnapshot;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CountryQueryServiceTest {

    private ReferenceDataService referenceDataService;
    private CountryQueryService queryService;

    @BeforeEach
    void setUp() {
        referenceDataService = new ReferenceDataService(new SimpleMeterRegistry(), Duration.ofHours(26));
        queryService = new CountryQueryService(referenceDataService);
        referenceDataService.update(sampleSnapshot());
    }

    @Test
    void searchByName_isCaseInsensitiveAndPartial() {
        Page<Country> page = queryService.search(
                new CountrySearchCriteria("ken", null, null, null), PageRequest.of(0, 20));
        assertThat(page.getContent()).extracting(Country::isoCode).containsExactly("KE");
    }

    @Test
    void filterByContinent_matchesCodeOrName() {
        assertThat(queryService.search(new CountrySearchCriteria(null, "EU", null, null), PageRequest.of(0, 20))
                .getTotalElements()).isEqualTo(2);
        assertThat(queryService.search(new CountrySearchCriteria(null, "Europe", null, null), PageRequest.of(0, 20))
                .getTotalElements()).isEqualTo(2);
    }

    @Test
    void filterByLanguage_matchesCodeOrName() {
        Page<Country> byCode = queryService.search(
                new CountrySearchCriteria(null, null, null, "sw"), PageRequest.of(0, 20));
        assertThat(byCode).extracting(Country::isoCode).containsExactlyInAnyOrder("KE");
    }

    @Test
    void currencyPeers_excludeTheCountryItself() {
        Page<Country> peers = queryService.findCurrencyPeers("FR", PageRequest.of(0, 20));
        assertThat(peers).extracting(Country::isoCode).containsExactly("DE");
    }

    @Test
    void sortDescending_isApplied() {
        Page<Country> page = queryService.search(new CountrySearchCriteria(null, null, null, null),
                PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "name")));
        assertThat(page.getContent().get(0).name()).isEqualTo("United Kingdom");
    }

    @Test
    void pagination_returnsRequestedSliceAndTotals() {
        Page<Country> page = queryService.search(new CountrySearchCriteria(null, null, null, null),
                PageRequest.of(0, 2, Sort.by("name")));
        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(4);
        assertThat(page.getTotalPages()).isEqualTo(2);
    }

    @Test
    void unknownSortProperty_isRejected() {
        assertThatThrownBy(() -> queryService.search(new CountrySearchCriteria(null, null, null, null),
                PageRequest.of(0, 20, Sort.by("population"))))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void unknownIsoCode_throwsNotFound() {
        assertThatThrownBy(() -> queryService.getByIsoCode("ZZ"))
                .isInstanceOf(CountryNotFoundException.class);
    }

    @Test
    void emptySnapshot_throwsUnavailable() {
        referenceDataService.update(ReferenceDataSnapshot.empty());
        assertThatThrownBy(() -> queryService.search(new CountrySearchCriteria(null, null, null, null), PageRequest.of(0, 20)))
                .isInstanceOf(ReferenceDataUnavailableException.class);
    }

    private static ReferenceDataSnapshot sampleSnapshot() {
        Country ke = new Country("KE", "Kenya", "Nairobi", "254", "AF", "Africa", "KES", "Kenyan Shilling",
                List.of(new Language("sw", "Swahili")), null);
        Country gb = new Country("GB", "United Kingdom", "London", "44", "EU", "Europe", "GBP", "Pound",
                List.of(new Language("en", "English")), null);
        Country fr = new Country("FR", "France", "Paris", "33", "EU", "Europe", "EUR", "Euro",
                List.of(new Language("fr", "French")), null);
        Country de = new Country("DE", "Germany", "Berlin", "49", "NAM", "North America", "EUR", "Euro",
                List.of(new Language("de", "German")), null);
        return new ReferenceDataSnapshot(
                List.of(ke, gb, fr, de),
                List.of(new Continent("AF", "Africa"), new Continent("EU", "Europe")),
                List.of(new Currency("KES", "Kenyan Shilling"), new Currency("EUR", "Euro")),
                Instant.now());
    }
}
