package com.loop.dfs.rdas.api;

import com.loop.dfs.rdas.api.error.CountryNotFoundException;
import com.loop.dfs.rdas.api.error.InvalidRequestException;
import com.loop.dfs.rdas.application.CountryQueryService;
import com.loop.dfs.rdas.application.CountrySearchCriteria;
import com.loop.dfs.rdas.application.ReferenceDataService;
import com.loop.dfs.rdas.domain.model.Country;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import com.loop.dfs.rdas.config.AdminApiKeyFilter;
import com.loop.dfs.rdas.config.SecurityConfig;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CountryController.class)
@Import({CountryMapper.class, SecurityConfig.class, AdminApiKeyFilter.class})
class CountryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CountryQueryService queryService;

    @MockBean
    private ReferenceDataService referenceDataService;

    private final Country kenya = new Country("KE", "Kenya", "Nairobi", "254", "AF", "Africa",
            "KES", "Kenyan Shilling", List.of(), null);

    @BeforeEach
    void stubMeta() {
        when(referenceDataService.dataAsOf()).thenReturn(Instant.parse("2026-06-11T08:00:00Z"));
        when(referenceDataService.isStale()).thenReturn(false);
    }

    @Test
    void search_returnsPagedEnvelopeWithMeta() throws Exception {
        Page<Country> page = new PageImpl<>(List.of(kenya), PageRequest.of(0, 20), 1);
        when(queryService.search(any(CountrySearchCriteria.class), any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/api/v1/countries").param("name", "ken"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].isoCode").value("KE"))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.meta.stale").value(false));
    }

    @Test
    void getByIsoCode_returnsDetail() throws Exception {
        when(queryService.getByIsoCode(eq("KE"))).thenReturn(kenya);

        mockMvc.perform(get("/api/v1/countries/KE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isoCode").value("KE"))
                .andExpect(jsonPath("$.data.currencyName").value("Kenyan Shilling"));
    }

    @Test
    void getByIsoCode_notFound_returns404ProblemDetail() throws Exception {
        when(queryService.getByIsoCode(eq("ZZ"))).thenThrow(new CountryNotFoundException("ZZ"));

        mockMvc.perform(get("/api/v1/countries/ZZ"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Country not found"));
    }

    @Test
    void invalidSort_returns400ProblemDetail() throws Exception {
        when(queryService.search(any(CountrySearchCriteria.class), any(Pageable.class)))
                .thenThrow(new InvalidRequestException("Unsupported sort property 'population'"));

        mockMvc.perform(get("/api/v1/countries").param("sort", "population"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"));
    }

    @Test
    void invalidIsoCodePattern_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/countries/TOOLONG"))
                .andExpect(status().isBadRequest());
    }
}
