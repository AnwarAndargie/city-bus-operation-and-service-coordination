package com.busnexus.dto.workflow;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record WorkflowCreateRequest(
        @NotNull Long taskId,
        @NotBlank String definitionCode
) {
}
