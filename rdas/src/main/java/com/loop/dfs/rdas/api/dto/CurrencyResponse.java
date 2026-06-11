package com.loop.dfs.rdas.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "A currency")
public record CurrencyResponse(@Schema(example = "KES") String isoCode, @Schema(example = "Kenyan Shilling") String name) {
}
