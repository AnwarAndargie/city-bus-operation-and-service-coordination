package com.busnexus.service;

import com.busnexus.dto.auth.LoginRequest;
import com.busnexus.dto.passenger.NotificationPreferenceRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidationContractTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    void shouldRejectPasswordShorterThanEightCharacters() {
        var violations = validator.validate(new LoginRequest("admin01", "short"));
        assertFalse(violations.isEmpty());
    }

    @Test
    void shouldRejectNegativeReminderMinutes() {
        var violations = validator.validate(new NotificationPreferenceRequest(true, true, "22:00", "07:00", -1));
        assertFalse(violations.isEmpty());
    }

    @Test
    void shouldAcceptValidNotificationPreference() {
        var violations = validator.validate(new NotificationPreferenceRequest(true, true, "22:00", "07:00", 10));
        assertTrue(violations.isEmpty());
    }
}
