package com.busnexus.dto.auth;

import java.time.OffsetDateTime;
import java.util.Set;

public record LoginResponse(
        String token,
        OffsetDateTime expiresAt,
        UserSummary user
) {
    public record UserSummary(Long id, String username, Set<String> roles) {
    }
}
