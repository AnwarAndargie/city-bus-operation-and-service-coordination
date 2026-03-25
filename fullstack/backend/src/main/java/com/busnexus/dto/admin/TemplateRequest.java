package com.busnexus.dto.admin;

import jakarta.validation.constraints.NotBlank;

public record TemplateRequest(
        @NotBlank String code,
        @NotBlank String title,
        @NotBlank String body,
        @NotBlank String sensitivityLevel,
        boolean enabled
) {
}
