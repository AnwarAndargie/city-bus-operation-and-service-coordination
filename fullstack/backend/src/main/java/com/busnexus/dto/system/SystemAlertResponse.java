package com.busnexus.dto.system;

import java.time.OffsetDateTime;

public record SystemAlertResponse(
        Long id,
        String alertType,
        String severity,
        String status,
        String message,
        String detailsJson,
        OffsetDateTime createdAt
) {
}
