package com.loop.dfs.rdas.api;

import com.loop.dfs.rdas.api.dto.ContinentResponse;
import com.loop.dfs.rdas.api.dto.CurrencyResponse;
import com.loop.dfs.rdas.api.dto.DataMeta;
import com.loop.dfs.rdas.api.dto.LanguageResponse;
import com.loop.dfs.rdas.api.dto.ResourceResponse;
import com.loop.dfs.rdas.application.CountryQueryService;
import com.loop.dfs.rdas.application.ReferenceDataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Reference-list endpoints: the distinct continents, currencies and languages
 * present in the dataset. Useful for populating client-side filter dropdowns.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Reference lists", description = "Continents, currencies and languages")
public class ReferenceController {

    private final CountryQueryService queryService;
    private final ReferenceDataService referenceDataService;
    private final CountryMapper mapper;

    public ReferenceController(CountryQueryService queryService,
                               ReferenceDataService referenceDataService,
                               CountryMapper mapper) {
        this.queryService = queryService;
        this.referenceDataService = referenceDataService;
        this.mapper = mapper;
    }

    @GetMapping("/continents")
    @Operation(summary = "List all continents")
    public ResourceResponse<List<ContinentResponse>> continents() {
        List<ContinentResponse> data = queryService.continents().stream().map(mapper::toContinent).toList();
        return ResourceResponse.of(data, meta());
    }

    @GetMapping("/currencies")
    @Operation(summary = "List all currencies")
    public ResourceResponse<List<CurrencyResponse>> currencies() {
        List<CurrencyResponse> data = queryService.currencies().stream().map(mapper::toCurrency).toList();
        return ResourceResponse.of(data, meta());
    }

    @GetMapping("/languages")
    @Operation(summary = "List all languages present in the dataset")
    public ResourceResponse<List<LanguageResponse>> languages() {
        List<LanguageResponse> data = queryService.languages().stream().map(mapper::toLanguage).toList();
        return ResourceResponse.of(data, meta());
    }

    private DataMeta meta() {
        return new DataMeta(referenceDataService.dataAsOf(), referenceDataService.isStale());
    }
}
