package com.busnexus.dto.workflow;

import java.time.OffsetDateTime;

public record WorkflowInstanceResponse(
        Long id,
        Long taskId,
        String definitionCode,
        String status,
        OffsetDateTime deadlineAt,
        OffsetDateTime updatedAt
) {
}
