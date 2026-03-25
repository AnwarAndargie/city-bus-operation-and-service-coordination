package com.busnexus.service;

import com.busnexus.common.AppException;
import com.busnexus.common.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class SearchScoringService {

    public BigDecimal calculateFinalScore(BigDecimal frequencyPriority,
                                          BigDecimal stopPopularity,
                                          BigDecimal frequencyWeight,
                                          BigDecimal stopPopularityWeight) {
        validateNonNegative(frequencyPriority, "frequencyPriority");
        validateNonNegative(stopPopularity, "stopPopularity");
        validateNonNegative(frequencyWeight, "frequencyWeight");
        validateNonNegative(stopPopularityWeight, "stopPopularityWeight");
        return frequencyPriority.multiply(frequencyWeight)
                .add(stopPopularity.multiply(stopPopularityWeight))
                .setScale(3, RoundingMode.HALF_UP);
    }

    private void validateNonNegative(BigDecimal value, String field) {
        if (value == null) {
            throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, field + " is required");
        }
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, field + " must be non-negative");
        }
    }
}
