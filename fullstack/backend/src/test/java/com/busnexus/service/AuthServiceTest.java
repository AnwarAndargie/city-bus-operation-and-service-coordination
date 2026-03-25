package com.busnexus.service;

import com.busnexus.common.AppException;
import com.busnexus.dto.auth.LoginRequest;
import com.busnexus.entity.UserEntity;
import com.busnexus.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private UserRoleRepository userRoleRepository;
    @Mock private UserSessionRepository userSessionRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, userRoleRepository, userSessionRepository, passwordEncoder);
    }

    @Test
    void loginShouldSucceedForValidCredentials() {
        UserEntity user = new UserEntity();
        setId(user, 2L);
        user.setUsername("dispatcher01");
        user.setPasswordHash("hashed");
        user.setEnabled(true);
        user.setCreatedAt(OffsetDateTime.now());
        user.setUpdatedAt(OffsetDateTime.now());

        when(userRepository.findByUsername("dispatcher01")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("SecurePass123", "hashed")).thenReturn(true);
        when(userRoleRepository.findRoleCodesByUserId(2L)).thenReturn(List.of("DISPATCHER"));
        when(userSessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var response = authService.login(new LoginRequest("dispatcher01", "SecurePass123"));

        assertNotNull(response.token());
        assertNotNull(response.expiresAt());
    }

    @Test
    void loginShouldFailForInvalidPassword() {
        UserEntity user = new UserEntity();
        setId(user, 2L);
        user.setUsername("dispatcher01");
        user.setPasswordHash("hashed");

        when(userRepository.findByUsername("dispatcher01")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("badpass", "hashed")).thenReturn(false);

        assertThrows(AppException.class, () -> authService.login(new LoginRequest("dispatcher01", "badpass")));
    }

    private void setId(UserEntity user, Long id) {
        try {
            var field = UserEntity.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(user, id);
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }
    }
}
