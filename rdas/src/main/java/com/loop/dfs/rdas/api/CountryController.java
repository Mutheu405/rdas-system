package com.loop.dfs.rdas.api;

import com.loop.dfs.rdas.api.dto.CountryDetailResponse;
import com.loop.dfs.rdas.api.dto.CountrySummaryResponse;
import com.loop.dfs.rdas.api.dto.DataMeta;
import com.loop.dfs.rdas.api.dto.PageResponse;
import com.loop.dfs.rdas.api.dto.ResourceResponse;
import com.loop.dfs.rdas.application.CountryQueryService;
import com.loop.dfs.rdas.application.CountrySearchCriteria;
import com.loop.dfs.rdas.application.ReferenceDataService;
import com.loop.dfs.rdas.domain.model.Country;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Country search and detail endpoints.
 *
 * <p>Search supports filtering (name, continent, currency, language), sorting and
 * pagination. Sorting is restricted to an allow-list of fields; page size is
 * capped centrally via {@code spring.data.web.pageable.max-page-size}.
 */
@RestController
@RequestMapping("/api/v1/countries")
@Validated
@Tag(name = "Countries", description = "Search and retrieve country reference data")
public class CountryController {

    private static final String ISO_PATTERN = "^[A-Za-z]{2,3}$";

    private final CountryQueryService queryService;
    private final ReferenceDataService referenceDataService;
    private final CountryMapper mapper;

    public CountryController(CountryQueryService queryService,
                             ReferenceDataService referenceDataService,
                             CountryMapper mapper) {
        this.queryService = queryService;
        this.referenceDataService = referenceDataService;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "Search countries",
            description = "Filter by name (partial), continent (code or name), currency (ISO code) and "
                    + "language (code or name). Supports pagination and sorting on: name, isoCode, "
                    + "capitalCity, continentName, currencyCode.")
    public PageResponse<CountrySummaryResponse> search(
            @Parameter(description = "Partial, case-insensitive country name")
            @RequestParam(required = false) @Size(max = 100) String name,
            @Parameter(description = "Continent code (e.g. AF) or name (e.g. Africa)")
            @RequestParam(required = false) @Size(max = 50) String continent,
            @Parameter(description = "Currency ISO code (e.g. KES)")
            @RequestParam(required = false) @Size(max = 10) String currency,
            @Parameter(description = "Language code (e.g. sw) or name (e.g. Swahili)")
            @RequestParam(required = false) @Size(max = 50) String language,
            @ParameterObject @PageableDefault(size = 20, sort = "name") Pageable pageable) {

        CountrySearchCriteria criteria = new CountrySearchCriteria(name, continent, currency, language);
        Page<Country> page = queryService.search(criteria, pageable);
        return PageResponse.from(page, mapper::toSummary, meta());
    }

    @GetMapping("/{isoCode}")
    @Operation(summary = "Get country detail by ISO code")
    public ResourceResponse<CountryDetailResponse> getByIsoCode(
            @PathVariable @Pattern(regexp = ISO_PATTERN, message = "isoCode must be a 2-3 letter code") String isoCode) {
        Country country = queryService.getByIsoCode(isoCode);
        return ResourceResponse.of(mapper.toDetail(country), meta());
    }

    @GetMapping("/{isoCode}/currency-peers")
    @Operation(summary = "List countries sharing the same currency as the given country")
    public PageResponse<CountrySummaryResponse> currencyPeers(
            @PathVariable @Pattern(regexp = ISO_PATTERN, message = "isoCode must be a 2-3 letter code") String isoCode,
            @ParameterObject @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        Page<Country> page = queryService.findCurrencyPeers(isoCode, pageable);
        return PageResponse.from(page, mapper::toSummary, meta());
    }

    private DataMeta meta() {
        return new DataMeta(referenceDataService.dataAsOf(), referenceDataService.isStale());
    }
}
