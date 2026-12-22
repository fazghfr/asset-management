package com.sreeyasewu.assetlending.common;

public record ApiResponse<T>(String message, T data) {
    public static <T> ApiResponse<T> success(T data) { return new ApiResponse<>("Success", data); }
}
