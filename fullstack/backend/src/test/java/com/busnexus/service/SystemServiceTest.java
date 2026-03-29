package com.busnexus.service;

import com.busnexus.auth.AuthzService;
import com.busnexus.auth.CurrentUser;
import com.busnexus.repository.SystemAlertRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitAdmin;

import java.time.Duration;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SystemServiceTest {

    @Mock private AuthzService authzService;
    @Mock private SystemAlertRepository systemAlertRepository;
    @Mock private RabbitAdmin rabbitAdmin;

    private MeterRegistry meterRegistry;
    private SystemService systemService;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        systemService = new SystemService(
                authzService,
                systemAlertRepository,
                meterRegistry,
                rabbitAdmin,
                new com.fasterxml.jackson.databind.ObjectMapper(),
                100,
                500.0
        );
        when(authzService.requireRole("ADMIN")).thenReturn(new CurrentUser(1L, "admin01", Set.of("ADMIN"), "t"));
    }

    @Test
    void diagnosticsShouldTriggerAlertWhenThresholdExceeded() {
        Timer timer = Timer.builder("http.server.requests").register(meterRegistry);
        timer.record(Duration.ofMillis(800));

        QueueInformation notificationInfo = mock(QueueInformation.class);
        QueueInformation workflowInfo = mock(QueueInformation.class);
        QueueInformation escalationInfo = mock(QueueInformation.class);
        when(notificationInfo.getMessageCount()).thenReturn(60);
        when(workflowInfo.getMessageCount()).thenReturn(55);
        when(escalationInfo.getMessageCount()).thenReturn(10);
        when(rabbitAdmin.getQueueInfo("busnexus.notifications")).thenReturn(notificationInfo);
        when(rabbitAdmin.getQueueInfo("busnexus.workflow")).thenReturn(workflowInfo);
        when(rabbitAdmin.getQueueInfo("busnexus.escalation")).thenReturn(escalationInfo);
        when(systemAlertRepository.existsByAlertTypeAndStatus("RUNTIME_PERFORMANCE", "OPEN")).thenReturn(false);

        var result = systemService.diagnostics();

        assertTrue(result.alertTriggered());
        verify(systemAlertRepository).save(any());
    }

    @Test
    void diagnosticsShouldNotCreateAlertWhenHealthy() {
        Timer timer = Timer.builder("http.server.requests").register(meterRegistry);
        timer.record(Duration.ofMillis(120));

        QueueInformation notificationInfo = mock(QueueInformation.class);
        when(notificationInfo.getMessageCount()).thenReturn(2);
        when(rabbitAdmin.getQueueInfo("busnexus.notifications")).thenReturn(notificationInfo);
        when(rabbitAdmin.getQueueInfo("busnexus.workflow")).thenReturn(notificationInfo);
        when(rabbitAdmin.getQueueInfo("busnexus.escalation")).thenReturn(notificationInfo);

        var result = systemService.diagnostics();

        assertFalse(result.alertTriggered());
        verify(systemAlertRepository, never()).save(any());
    }
}
