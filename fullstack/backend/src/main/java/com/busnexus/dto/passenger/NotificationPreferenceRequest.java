package com.busnexus.dto.passenger;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record NotificationPreferenceRequest(
        @NotNull Boolean enabled,
        @NotNull Boolean dndEnabled,
        @NotNull String dndStart,
        @NotNull String dndEnd,
        @Min(1) int remindBeforeMinutes
) {
}
