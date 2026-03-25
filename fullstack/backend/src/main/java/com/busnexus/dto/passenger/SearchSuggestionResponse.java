package com.busnexus.dto.passenger;

public record SearchSuggestionResponse(
        String type,
        Long id,
        String display,
        String matchedBy
) {
}
