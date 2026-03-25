package com.busnexus.service;

import com.busnexus.common.AppException;
import com.busnexus.common.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class DataStandardizationService {

    private static final Pattern NUMBER_PATTERN = Pattern.compile("(-?\\d+(?:\\.\\d+)?)");

    public BigDecimal normalizeAreaToSquareMeters(String raw) {
        String normalized = normalizeMissingValue(raw);
        if (normalized == null) {
            return null;
        }
        BigDecimal value = extractNumber(normalized);
        String lower = normalized.toLowerCase(Locale.ROOT);
        if (lower.contains("㎡") || lower.contains("m2") || lower.contains("sqm") || lower.matches("^-?\\d+(?:\\.\\d+)?$")) {
            return value.setScale(2, RoundingMode.HALF_UP);
        }
        throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Unsupported area unit");
    }

    public BigDecimal normalizePriceToYuanPerMonth(String raw) {
        String normalized = normalizeMissingValue(raw);
        if (normalized == null) {
            return null;
        }
        BigDecimal value = extractNumber(normalized);
        String lower = normalized.toLowerCase(Locale.ROOT);
        if (lower.contains("/day") || lower.contains("per day") || lower.contains("元/天")) {
            return value.multiply(BigDecimal.valueOf(30)).setScale(2, RoundingMode.HALF_UP);
        }
        if (lower.contains("/month") || lower.contains("per month") || lower.contains("元/月") || lower.contains("yuan/month") || lower.matches("^-?\\d+(?:\\.\\d+)?$")) {
            return value.setScale(2, RoundingMode.HALF_UP);
        }
        throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Unsupported price unit");
    }

    public String normalizeMissingValue(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("null") || trimmed.equalsIgnoreCase("n/a")
                || trimmed.equals("--") || trimmed.equalsIgnoreCase("missing")) {
            return null;
        }
        return trimmed;
    }

    private BigDecimal extractNumber(String raw) {
        Matcher matcher = NUMBER_PATTERN.matcher(raw);
        if (!matcher.find()) {
            throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Numeric value is required");
        }
        return new BigDecimal(matcher.group(1));
    }
}
