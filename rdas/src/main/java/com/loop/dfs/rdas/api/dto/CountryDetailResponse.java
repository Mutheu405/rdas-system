package com.loop.dfs.rdas.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/** Full country detail. */
@Schema(description = "Full country detail")
public record CountryDetailResponse(
        @Schema(example = "KE") String isoCode,
        @Schema(example = "Kenya") String name,
        @Schema(example = "Nairobi") String capitalCity,
        @Schema(example = "+254") String phoneCode,
        @Schema(example = "AF") String continentCode,
        @Schema(example = "Africa") String continentName,
        @Schema(example = "KES") String currencyCode,
        @Schema(example = "Kenyan Shilling") String currencyName,
        List<LanguageResponse> languages,
        String flagUrl) {
}
