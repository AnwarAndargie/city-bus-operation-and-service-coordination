package com.busnexus.dto.dispatcher;

import jakarta.validation.constraints.NotBlank;

public record TaskDecisionRequest(
        @NotBlank String comment
) {
}
