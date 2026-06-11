package com.loop.dfs.rdas.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Compact country projection for list/search results. */
@Schema(description = "Compact country representation used in list and search results")
public record CountrySummaryResponse(
        @Schema(example = "KE") String isoCode,
        @Schema(example = "Kenya") String name,
        @Schema(example = "Nairobi") String capitalCity,
        @Schema(example = "Africa") String continentName,
        @Schema(example = "KES") String currencyCode,
        String flagUrl) {
}
