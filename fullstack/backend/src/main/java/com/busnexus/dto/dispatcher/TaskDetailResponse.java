package com.busnexus.dto.dispatcher;

import com.busnexus.dto.workflow.WorkflowTransitionResponse;

import java.time.OffsetDateTime;
import java.util.List;

public record TaskDetailResponse(
        Long id,
        String category,
        String status,
        String title,
        String payloadJson,
        OffsetDateTime submittedAt,
        OffsetDateTime updatedAt,
        OffsetDateTime deadlineAt,
        Long workflowInstanceId,
        String workflowStatus,
        List<WorkflowTransitionResponse> history
) {
}
