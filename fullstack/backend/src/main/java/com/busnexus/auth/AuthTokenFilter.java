package com.busnexus.auth;

import com.busnexus.entity.UserSessionEntity;
import com.busnexus.repository.UserRoleRepository;
import com.busnexus.repository.UserSessionRepository;
import com.busnexus.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.HashSet;
import java.time.OffsetDateTime;
import java.util.Set;

@Component
public class AuthTokenFilter extends OncePerRequestFilter {

    private final UserSessionRepository userSessionRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserRepository userRepository;

    public AuthTokenFilter(UserSessionRepository userSessionRepository,
                           UserRoleRepository userRoleRepository,
                           UserRepository userRepository) {
        this.userSessionRepository = userSessionRepository;
        this.userRoleRepository = userRoleRepository;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                String token = authHeader.substring(7);
                userSessionRepository.findActiveSessionWithUserByToken(token)
                        .filter(session -> session.getExpiresAt().isAfter(OffsetDateTime.now()))
                        .ifPresent(session -> setAuthContext(session, token));
            }
            filterChain.doFilter(request, response);
        } finally {
            AuthContext.clear();
        }
    }

    private void setAuthContext(UserSessionEntity session, String token) {
        Long userId = session.getUser().getId();
        String username = userRepository.findById(userId).map(user -> user.getUsername()).orElse("unknown");
        Set<String> roles = new HashSet<>(userRoleRepository.findRoleCodesByUserId(userId));
        AuthContext.set(new CurrentUser(userId, username, roles, token));
    }
}
