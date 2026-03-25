package com.busnexus.dto.passenger;

import java.time.OffsetDateTime;

public record ReservationResponse(
        Long id,
        Long stopId,
        String stopName,
        String routeNumber,
        OffsetDateTime scheduledStartTime,
        String status,
        OffsetDateTime createdAt
) {
}
