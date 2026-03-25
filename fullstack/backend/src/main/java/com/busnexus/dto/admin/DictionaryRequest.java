package com.busnexus.dto.admin;

import jakarta.validation.constraints.NotBlank;

public record DictionaryRequest(
        @NotBlank String dictionaryType,
        @NotBlank String dictionaryKey,
        @NotBlank String dictionaryValue,
        boolean enabled
) {
}
