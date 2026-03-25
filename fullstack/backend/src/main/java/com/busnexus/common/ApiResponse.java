package com.busnexus.common;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        boolean success,
        String message,
        T data,
        String errorCode,
        List<ApiValidationError> errors,
        Instant timestamp,
        String traceId
) {
    public static <T> ApiResponse<T> ok(String message, T data, String traceId) {
        return new ApiResponse<>(true, message, data, null, null, Instant.now(), traceId);
    }

    public static <T> ApiResponse<T> error(String message,
                                           String errorCode,
                                           List<ApiValidationError> errors,
                                           String traceId) {
        return new ApiResponse<>(false, message, null, errorCode, errors, Instant.now(), traceId);
    }
}
