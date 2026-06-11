package com.loop.dfs.rdas.api.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/** Stable, transport-friendly pagination envelope (decoupled from Spring's internal Page shape). */
public record PageResponse<T>(List<T> content, PageMeta page, DataMeta meta) {

    public record PageMeta(int number, int size, long totalElements, int totalPages, boolean first, boolean last, String sort) {
    }

    public static <S, T> PageResponse<T> from(Page<S> page, Function<S, T> mapper, DataMeta meta) {
        List<T> content = page.getContent().stream().map(mapper).toList();
        PageMeta pageMeta = new PageMeta(
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast(),
                page.getSort().toString());
        return new PageResponse<>(content, pageMeta, meta);
    }
}
