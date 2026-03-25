package com.busnexus.auth;

import java.util.Set;

public record CurrentUser(Long id, String username, Set<String> roles, String token) {
    public boolean hasRole(String role) {
        return roles.contains(role);
    }
}
