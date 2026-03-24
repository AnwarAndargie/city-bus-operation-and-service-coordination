package com.busnexus.common;

import java.time.Instant;

public record ApiResponse<T>(
        boolean success,
        String message,
        T data,
        Instant timestamp,
        String traceId
) {
    public static <T> ApiResponse<T> ok(String message, T data, String traceId) {
        return new ApiResponse<>(true, message, data, Instant.now(), traceId);
    }
}
