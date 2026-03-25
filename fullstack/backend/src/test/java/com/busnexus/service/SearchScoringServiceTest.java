package com.busnexus.service;

import com.busnexus.common.AppException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SearchScoringServiceTest {

    private final SearchScoringService service = new SearchScoringService();

    @Test
    void shouldCalculateFinalScoreForNormalInput() {
        BigDecimal score = service.calculateFinalScore(new BigDecimal("0.91"), new BigDecimal("0.87"),
                new BigDecimal("0.6"), new BigDecimal("0.4"));

        assertEquals(new BigDecimal("0.894"), score);
    }

    @Test
    void shouldCalculateFinalScoreForBoundaryInput() {
        BigDecimal score = service.calculateFinalScore(BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ONE);

        assertEquals(new BigDecimal("1.000"), score);
    }

    @Test
    void shouldRejectNegativeValues() {
        assertThrows(AppException.class, () -> service.calculateFinalScore(new BigDecimal("-0.1"), BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ZERO));
    }

    @Test
    void shouldRejectNullValues() {
        assertThrows(AppException.class, () -> service.calculateFinalScore(null, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ZERO));
    }
}
