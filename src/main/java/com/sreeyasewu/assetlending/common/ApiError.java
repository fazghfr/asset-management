package com.sreeyasewu.assetlending.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Map;
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(String message, String errorCode, Map<String, String> fieldErrors) {
    public ApiError(String message, String errorCode) { this(message, errorCode, null); }
}
