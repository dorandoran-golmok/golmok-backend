package com.golmok.adapter.in.web.dto;

import com.golmok.application.port.out.PageResult;
import java.util.List;
import java.util.function.Function;

public record PageResponse<T>(
    List<T> items, int page, int size, long totalElements, int totalPages) {

  public static <S, T> PageResponse<T> from(PageResult<S> result, Function<S, T> mapper) {
    PageResult<T> mapped = result.map(mapper);
    return new PageResponse<>(
        mapped.items(), mapped.page(), mapped.size(), mapped.totalElements(), mapped.totalPages());
  }
}
