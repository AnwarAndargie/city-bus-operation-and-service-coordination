package com.busnexus.service;

import com.busnexus.entity.NotificationPreferenceEntity;
import com.busnexus.mq.EventPublisher;
import com.busnexus.repository.MessageRepository;
import com.busnexus.repository.MessageTemplateRepository;
import com.busnexus.repository.NotificationPreferenceRepository;
import com.busnexus.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock private EventPublisher eventPublisher;
    @Mock private RabbitTemplate rabbitTemplate;
    @Mock private MessageTemplateRepository messageTemplateRepository;
    @Mock private NotificationPreferenceRepository notificationPreferenceRepository;
    @Mock private MessageRepository messageRepository;
    @Mock private UserRepository userRepository;

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService(eventPublisher, rabbitTemplate, messageTemplateRepository,
                notificationPreferenceRepository, messageRepository, userRepository);
    }

    @Test
    void shouldDeferNotificationWhenDndWindowIsActive() {
        NotificationPreferenceEntity pref = new NotificationPreferenceEntity();
        pref.setEnabled(true);
        pref.setDndEnabled(true);
        pref.setDndStart(LocalTime.of(0, 0));
        pref.setDndEnd(LocalTime.of(0, 0));

        when(notificationPreferenceRepository.findByUser_Id(1L)).thenReturn(Optional.of(pref));
        when(rabbitTemplate.receiveAndConvert("busnexus.notifications"))
                .thenReturn(Map.of(
                        "traceId", "trace-1",
                        "payload", Map.of(
                                "userId", 1,
                                "templateCode", "REMINDER_UPCOMING",
                                "eventType", "REMINDER_DUE",
                                "variables", Map.of("stopName", "A"),
                                "deliverAfter", OffsetDateTime.now().minusMinutes(1).toString()
                        )
                ))
                .thenReturn(null);

        notificationService.processNotificationQueue();

        verify(eventPublisher).publishNotification(eq("REMINDER_DUE"), eq("trace-1"), any());
        verify(messageRepository, never()).save(any());
    }
}
