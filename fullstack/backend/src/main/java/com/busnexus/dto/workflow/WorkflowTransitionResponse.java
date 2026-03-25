package com.busnexus.dto.workflow;

import java.time.OffsetDateTime;

public record WorkflowTransitionResponse(
        Long id,
        String fromState,
        String toState,
        String action,
        String comment,
        OffsetDateTime createdAt
) {
}
