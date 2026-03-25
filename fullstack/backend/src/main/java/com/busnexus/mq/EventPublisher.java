package com.busnexus.mq;

import com.busnexus.common.AppException;
import com.busnexus.common.ErrorCode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

@Service
public class EventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public EventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishNotification(String eventType, String traceId, Map<String, Object> payload) {
        publish("notification", eventType, traceId, payload);
    }

    public void publishWorkflow(String eventType, String traceId, Map<String, Object> payload) {
        publish("workflow", eventType, traceId, payload);
    }

    public void publishEscalation(String eventType, String traceId, Map<String, Object> payload) {
        publish("escalation", eventType, traceId, payload);
    }

    private void publish(String routingKey, String eventType, String traceId, Map<String, Object> payload) {
        try {
            Map<String, Object> event = Map.of(
                    "eventId", UUID.randomUUID().toString(),
                    "eventType", eventType,
                    "occurredAt", OffsetDateTime.now().toString(),
                    "traceId", traceId == null ? "" : traceId,
                    "payload", payload
            );
            rabbitTemplate.convertAndSend(RabbitConfig.EVENTS_EXCHANGE, routingKey, event);
        } catch (Exception ex) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.QUEUE_PUBLISH_ERROR, "Failed to publish event");
        }
    }
}
