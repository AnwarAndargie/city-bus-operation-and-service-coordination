package com.busnexus.dto.integration;

import jakarta.validation.constraints.NotBlank;

public record IntegrationImportRequest(
        @NotBlank String sourceType,
        @NotBlank String payload
) {
}
