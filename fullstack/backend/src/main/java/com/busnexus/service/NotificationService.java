package com.busnexus.service;

import com.busnexus.common.AppException;
import com.busnexus.common.ErrorCode;
import com.busnexus.entity.MessageEntity;
import com.busnexus.entity.MessageTemplateEntity;
import com.busnexus.entity.NotificationPreferenceEntity;
import com.busnexus.entity.UserEntity;
import com.busnexus.mq.EventPublisher;
import com.busnexus.mq.RabbitConfig;
import com.busnexus.repository.MessageRepository;
import com.busnexus.repository.MessageTemplateRepository;
import com.busnexus.repository.NotificationPreferenceRepository;
import com.busnexus.repository.UserRepository;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;

@Service
public class NotificationService {

    private final EventPublisher eventPublisher;
    private final RabbitTemplate rabbitTemplate;
    private final MessageTemplateRepository messageTemplateRepository;
    private final NotificationPreferenceRepository notificationPreferenceRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;

    public NotificationService(EventPublisher eventPublisher,
                               RabbitTemplate rabbitTemplate,
                               MessageTemplateRepository messageTemplateRepository,
                               NotificationPreferenceRepository notificationPreferenceRepository,
                               MessageRepository messageRepository,
                               UserRepository userRepository) {
        this.eventPublisher = eventPublisher;
        this.rabbitTemplate = rabbitTemplate;
        this.messageTemplateRepository = messageTemplateRepository;
        this.notificationPreferenceRepository = notificationPreferenceRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
    }

    public void queueTemplateNotification(Long userId,
                                          String templateCode,
                                          String eventType,
                                          Map<String, Object> variables,
                                          OffsetDateTime deliverAfter,
                                          String traceId) {
        eventPublisher.publishNotification(eventType, traceId, Map.of(
                "userId", userId,
                "templateCode", templateCode,
                "eventType", eventType,
                "variables", variables,
                "deliverAfter", deliverAfter == null ? OffsetDateTime.now().toString() : deliverAfter.toString()
        ));
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void processNotificationQueue() {
        for (int i = 0; i < 200; i++) {
            Object raw = rabbitTemplate.receiveAndConvert(RabbitConfig.NOTIFICATION_QUEUE);
            if (!(raw instanceof Map<?, ?> event)) {
                break;
            }
            Map<?, ?> payload = (Map<?, ?>) event.get("payload");
            if (payload == null) {
                continue;
            }
            Long userId = Long.valueOf(String.valueOf(payload.get("userId")));
            String templateCode = String.valueOf(payload.get("templateCode"));
            String eventType = String.valueOf(payload.get("eventType"));
            OffsetDateTime deliverAfter = OffsetDateTime.parse(String.valueOf(payload.get("deliverAfter")));
            @SuppressWarnings("unchecked")
            Map<String, Object> variables = payload.get("variables") instanceof Map<?, ?> map
                    ? (Map<String, Object>) map
                    : Map.of();

            if (deliverAfter.isAfter(OffsetDateTime.now())) {
                queueTemplateNotification(userId, templateCode, eventType, variables, deliverAfter, String.valueOf(event.get("traceId")));
                continue;
            }
            NotificationPreferenceEntity preference = notificationPreferenceRepository.findByUser_Id(userId).orElse(null);
            if (preference != null && !preference.isEnabled()) {
                continue;
            }
            if (preference != null && preference.isDndEnabled() && isWithinDnd(preference, OffsetDateTime.now())) {
                queueTemplateNotification(userId, templateCode, eventType, variables, nextAllowedDelivery(preference, OffsetDateTime.now()), String.valueOf(event.get("traceId")));
                continue;
            }
            createMessage(userId, templateCode, eventType, variables);
        }
    }

    private void createMessage(Long userId, String templateCode, String eventType, Map<String, Object> variables) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "User not found"));
        MessageTemplateEntity template = messageTemplateRepository.findByCode(templateCode)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Message template not found"));
        MessageEntity message = new MessageEntity();
        message.setUser(user);
        message.setTitle(render(template.getTitle(), variables));
        message.setContent(render(template.getBody(), variables));
        message.setSensitivityLevel(template.getSensitivityLevel());
        message.setStatus("UNREAD");
        message.setEventType(eventType);
        message.setCreatedAt(OffsetDateTime.now());
        messageRepository.save(message);
    }

    private boolean isWithinDnd(NotificationPreferenceEntity preference, OffsetDateTime now) {
        LocalTime current = now.withOffsetSameInstant(ZoneOffset.UTC).toLocalTime();
        LocalTime start = preference.getDndStart();
        LocalTime end = preference.getDndEnd();
        if (start.equals(end)) {
            return true;
        }
        if (start.isBefore(end)) {
            return !current.isBefore(start) && current.isBefore(end);
        }
        return !current.isBefore(start) || current.isBefore(end);
    }

    private OffsetDateTime nextAllowedDelivery(NotificationPreferenceEntity preference, OffsetDateTime now) {
        LocalTime end = preference.getDndEnd();
        OffsetDateTime candidate = now.withHour(end.getHour()).withMinute(end.getMinute()).withSecond(0).withNano(0);
        if (!candidate.isAfter(now)) {
            candidate = candidate.plusDays(1);
        }
        return candidate;
    }

    private String render(String template, Map<String, Object> variables) {
        String result = template;
        for (Map.Entry<String, Object> entry : variables.entrySet()) {
            result = result.replace("{" + entry.getKey() + "}", String.valueOf(entry.getValue()));
        }
        return result;
    }
}
