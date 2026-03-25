package com.busnexus.dto.dispatcher;

import java.time.OffsetDateTime;

public record TaskItemResponse(
        Long id,
        String category,
        String status,
        String title,
        OffsetDateTime submittedAt,
        OffsetDateTime updatedAt
) {
}
