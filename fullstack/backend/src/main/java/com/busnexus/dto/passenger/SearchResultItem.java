package com.busnexus.dto.passenger;

import java.math.BigDecimal;
import java.util.List;

public record SearchResultItem(
        Long stopId,
        String stopName,
        List<String> routeNumbers,
        BigDecimal frequencyPriority,
        BigDecimal stopPopularity,
        BigDecimal finalScore
) {
}
