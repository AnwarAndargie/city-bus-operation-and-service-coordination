package com.busnexus.service;

import com.busnexus.entity.AuditLogEntity;
import com.busnexus.mq.RabbitConfig;
import com.busnexus.repository.AuditLogRepository;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Map;

@Component
public class WorkflowEventConsumer {

    private final RabbitTemplate rabbitTemplate;
    private final AuditLogRepository auditLogRepository;

    public WorkflowEventConsumer(RabbitTemplate rabbitTemplate, AuditLogRepository auditLogRepository) {
        this.rabbitTemplate = rabbitTemplate;
        this.auditLogRepository = auditLogRepository;
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void consumeWorkflowEvents() {
        drainQueue(RabbitConfig.WORKFLOW_QUEUE, "WORKFLOW_EVENT");
        drainQueue(RabbitConfig.ESCALATION_QUEUE, "ESCALATION_EVENT");
    }

    private void drainQueue(String queueName, String entityType) {
        for (int i = 0; i < 200; i++) {
            Object raw = rabbitTemplate.receiveAndConvert(queueName);
            if (!(raw instanceof Map<?, ?> event)) {
                break;
            }
            AuditLogEntity audit = new AuditLogEntity();
            audit.setEventType(String.valueOf(event.get("eventType")));
            audit.setEntityType(entityType);
            audit.setEntityId(String.valueOf(event.get("eventId")));
            audit.setTraceId(String.valueOf(event.get("traceId")));
            audit.setDetailsJson(String.valueOf(event.get("payload")));
            audit.setCreatedAt(OffsetDateTime.now());
            auditLogRepository.save(audit);
        }
    }
}
