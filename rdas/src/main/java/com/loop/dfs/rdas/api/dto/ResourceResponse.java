package com.loop.dfs.rdas.api.dto;

/** Envelope for a single resource, carrying freshness metadata alongside the payload. */
public record ResourceResponse<T>(T data, DataMeta meta) {
    public static <T> ResourceResponse<T> of(T data, DataMeta meta) {
        return new ResourceResponse<>(data, meta);
    }
}
