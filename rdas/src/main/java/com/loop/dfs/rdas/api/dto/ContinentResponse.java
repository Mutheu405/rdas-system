package com.loop.dfs.rdas.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "A continent")
public record ContinentResponse(@Schema(example = "AF") String code, @Schema(example = "Africa") String name) {
}
