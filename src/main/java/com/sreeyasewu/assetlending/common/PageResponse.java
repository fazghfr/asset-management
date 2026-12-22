package com.sreeyasewu.assetlending.common;

import org.springframework.data.domain.Page;
import java.util.List;
public record PageResponse<T>(String message, List<T> data, Pagination pagination) {
    public record Pagination(int page, int size, long totalElements, int totalPages) {}
    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>("Success", page.getContent(), new Pagination(page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages()));
    }
}
