package com.busnexus.dto.integration;

import java.time.OffsetDateTime;

import java.util.List;

public record IntegrationJobResponse(
        Long id,
        String sourceType,
        String status,
        String errorMessage,
        boolean changesDetected,
        boolean abnormalCleaningDetected,
        List<Long> dispatcherTaskIds,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
