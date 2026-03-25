package com.busnexus.dto.passenger;

import java.time.OffsetDateTime;

public record MessageItemResponse(
        Long id,
        String title,
        String content,
        String sensitivityLevel,
        String status,
        String eventType,
        OffsetDateTime createdAt,
        OffsetDateTime readAt
) {
}
