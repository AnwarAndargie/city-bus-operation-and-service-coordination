package com.busnexus.dto.dispatcher;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record TaskBatchRequest(
        @NotEmpty List<Long> taskIds,
        @NotBlank String action,
        @NotBlank String comment
) {
}
