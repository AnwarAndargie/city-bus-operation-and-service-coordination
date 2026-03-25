package com.busnexus.dto.passenger;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

public record CreateReservationRequest(
        @NotNull Long stopId,
        @NotBlank String routeNumber,
        @NotNull @Future OffsetDateTime scheduledStartTime
) {
}
