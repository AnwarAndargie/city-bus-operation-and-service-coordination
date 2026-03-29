package com.busnexus.service;

import com.busnexus.auth.AuthContext;
import com.busnexus.auth.CurrentUser;
import com.busnexus.common.AppException;
import com.busnexus.common.ErrorCode;
import com.busnexus.dto.auth.LoginRequest;
import com.busnexus.dto.auth.LoginResponse;
import com.busnexus.entity.*;
import com.busnexus.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserSessionRepository userSessionRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository,
                       UserRoleRepository userRoleRepository,
                       UserSessionRepository userSessionRepository,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.userSessionRepository = userSessionRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        UserEntity user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, ErrorCode.AUTH_FAILED, "Invalid credentials"));
        if (!user.isEnabled()) {
            log.warn("Login blocked for disabled account username={}", user.getUsername());
            throw new AppException(HttpStatus.FORBIDDEN, ErrorCode.AUTH_FAILED, "Invalid credentials");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new AppException(HttpStatus.UNAUTHORIZED, ErrorCode.AUTH_FAILED, "Invalid credentials");
        }

        UserSessionEntity session = new UserSessionEntity();
        session.setUser(user);
        session.setToken(UUID.randomUUID().toString());
        session.setCreatedAt(OffsetDateTime.now());
        session.setExpiresAt(OffsetDateTime.now().plusHours(8));
        session.setRevoked(false);
        userSessionRepository.save(session);

        Set<String> roles = Set.copyOf(userRoleRepository.findRoleCodesByUserId(user.getId()));
        log.info("User login succeeded username={} roles={} sessionExpiresAt={}", user.getUsername(), roles, session.getExpiresAt());

        return new LoginResponse(session.getToken(), session.getExpiresAt(),
                new LoginResponse.UserSummary(user.getId(), user.getUsername(), roles));
    }

    @Transactional
    public void logout() {
        CurrentUser currentUser = AuthContext.get();
        if (currentUser == null) {
            throw new AppException(HttpStatus.UNAUTHORIZED, ErrorCode.AUTH_FAILED, "Authentication required");
        }
        UserSessionEntity session = userSessionRepository.findByTokenAndRevokedFalse(currentUser.token())
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, ErrorCode.AUTH_FAILED, "Authentication required"));
        session.setRevoked(true);
        userSessionRepository.save(session);
    }

    public LoginResponse.UserSummary me() {
        CurrentUser currentUser = AuthContext.get();
        if (currentUser == null) {
            throw new AppException(HttpStatus.UNAUTHORIZED, ErrorCode.AUTH_FAILED, "Authentication required");
        }
        return new LoginResponse.UserSummary(currentUser.id(), currentUser.username(), currentUser.roles());
    }
}
