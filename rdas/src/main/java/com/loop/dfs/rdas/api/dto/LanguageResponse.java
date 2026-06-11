package com.loop.dfs.rdas.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "A language")
public record LanguageResponse(@Schema(example = "sw") String isoCode, @Schema(example = "Swahili") String name) {
}
