package com.busnexus.dto.passenger;

public record NotificationPreferenceResponse(
        boolean enabled,
        boolean dndEnabled,
        String dndStart,
        String dndEnd,
        int remindBeforeMinutes
) {
}
