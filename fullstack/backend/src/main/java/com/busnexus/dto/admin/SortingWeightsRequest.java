package com.busnexus.dto.admin;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record SortingWeightsRequest(
        @NotNull @DecimalMin("0.0") BigDecimal frequencyPriorityWeight,
        @NotNull @DecimalMin("0.0") BigDecimal stopPopularityWeight,
        String versionComment
) {
}
