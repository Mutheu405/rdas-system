package com.loop.dfs.rdas.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/**
 * Freshness metadata attached to every response so consumers always know how
 * current the data is — central to the resilience model: during an upstream
 * outage RDAS keeps serving with {@code stale=true} rather than failing.
 */
@Schema(description = "Freshness metadata for the served reference data")
public record DataMeta(
        @Schema(description = "When the served snapshot was last refreshed from upstream", example = "2026-06-11T08:00:00Z")
        Instant dataAsOf,
        @Schema(description = "True if the snapshot is older than the configured staleness threshold")
        boolean stale) {
}
