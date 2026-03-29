package com.busnexus.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.busnexus.common.AppException;
import com.busnexus.dto.auth.LoginRequest;
import com.busnexus.entity.UserEntity;
import com.busnexus.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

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
        user.setEnabled(true);

        when(userRepository.findByUsername("dispatcher01")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("badpass", "hashed")).thenReturn(false);

        AppException ex = assertThrows(AppException.class, () -> authService.login(new LoginRequest("dispatcher01", "badpass")));
        assertFalse(ex.getMessage().contains("badpass"));
        assertEquals("Invalid credentials", ex.getMessage());
    }

    @Test
    void loginShouldFailForDisabledUser() {
        UserEntity user = new UserEntity();
        setId(user, 9L);
        user.setUsername("disabled01");
        user.setPasswordHash("hashed");
        user.setEnabled(false);

        when(userRepository.findByUsername("disabled01")).thenReturn(Optional.of(user));

        AppException ex = assertThrows(AppException.class,
                () -> authService.login(new LoginRequest("disabled01", "password")));
        assertEquals("AUTH_FAILED", ex.getErrorCode());
    }

    @Test
    void loginLogsShouldNotContainRawCredentialsOrToken() {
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

        Logger logger = (Logger) LoggerFactory.getLogger(AuthService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            var response = authService.login(new LoginRequest("dispatcher01", "SecurePass123"));
            String logs = appender.list.stream().map(ILoggingEvent::getFormattedMessage).collect(Collectors.joining("\n"));

            assertFalse(logs.contains("SecurePass123"));
            assertFalse(logs.contains(response.token()));
        } finally {
            logger.detachAppender(appender);
        }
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
