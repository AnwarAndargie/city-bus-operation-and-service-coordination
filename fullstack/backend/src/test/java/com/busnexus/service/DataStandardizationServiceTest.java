package com.busnexus.service;

import com.busnexus.common.AppException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class DataStandardizationServiceTest {

    private final DataStandardizationService service = new DataStandardizationService();

    @Test
    void shouldNormalizeAreaToSquareMeters() {
        assertEquals(new BigDecimal("35.00"), service.normalizeAreaToSquareMeters("35㎡"));
        assertEquals(new BigDecimal("56.00"), service.normalizeAreaToSquareMeters("56 m2"));
    }

    @Test
    void shouldNormalizePriceToYuanPerMonth() {
        assertEquals(new BigDecimal("3000.00"), service.normalizePriceToYuanPerMonth("3000 yuan/month"));
        assertEquals(new BigDecimal("3000.00"), service.normalizePriceToYuanPerMonth("100元/天"));
    }

    @Test
    void shouldHandleMissingValues() {
        assertNull(service.normalizeMissingValue(null));
        assertNull(service.normalizeMissingValue("  "));
        assertNull(service.normalizeMissingValue("N/A"));
        assertEquals("value", service.normalizeMissingValue(" value "));
    }

    @Test
    void shouldRejectUnsupportedUnits() {
        assertThrows(AppException.class, () -> service.normalizeAreaToSquareMeters("20 acres"));
        assertThrows(AppException.class, () -> service.normalizePriceToYuanPerMonth("50 usd/week"));
    }
}
