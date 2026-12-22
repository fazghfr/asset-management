package com.sreeyasewu.assetlending.common;

import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
public final class QueryConventions {
    private QueryConventions() {}
    public static final int DEFAULT_PAGE = 0, DEFAULT_SIZE = 10, MAX_SIZE = 100;
    public static PageRequest assets(Integer page, Integer size) { return page(page, size, Sort.by("id").ascending()); }
    public static PageRequest requisitions(Integer page, Integer size) { return page(page, size, Sort.by(Sort.Order.desc("requestedAt"), Sort.Order.desc("id"))); }
    public static long positiveId(long id) {
        if (id <= 0) throw invalid("IDs must be positive.");
        return id;
    }
    private static PageRequest page(Integer page, Integer size, Sort sort) {
        int p = page == null ? DEFAULT_PAGE : page, s = size == null ? DEFAULT_SIZE : size;
        if (p < 0 || s < 1 || s > MAX_SIZE) throw invalid("Page must be nonnegative and size must be between 1 and 100.");
        return PageRequest.of(p, s, sort);
    }
    private static DomainException invalid(String message) { return new DomainException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message); }
}
