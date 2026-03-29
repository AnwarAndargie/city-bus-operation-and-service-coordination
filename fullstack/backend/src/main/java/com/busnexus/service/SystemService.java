package com.busnexus.service;

import com.busnexus.auth.AuthzService;
import com.busnexus.common.PageResponse;
import com.busnexus.dto.system.DiagnosticsResponse;
import com.busnexus.dto.system.SystemAlertResponse;
import com.busnexus.entity.SystemAlertEntity;
import com.busnexus.mq.RabbitConfig;
import com.busnexus.repository.SystemAlertRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.Map;

@Service
public class SystemService {

    private static final Logger log = LoggerFactory.getLogger(SystemService.class);

    private final AuthzService authzService;
    private final SystemAlertRepository systemAlertRepository;
    private final MeterRegistry meterRegistry;
    private final RabbitAdmin rabbitAdmin;
    private final ObjectMapper objectMapper;
    private final int queueBacklogThreshold;
    private final double apiP95ThresholdMs;

    public SystemService(AuthzService authzService,
                         SystemAlertRepository systemAlertRepository,
                         MeterRegistry meterRegistry,
                         RabbitAdmin rabbitAdmin,
                         ObjectMapper objectMapper,
                         @Value("${busnexus.alert.queue-backlog-threshold:1000}") int queueBacklogThreshold,
                         @Value("${busnexus.alert.api-p95-threshold-ms:500}") double apiP95ThresholdMs) {
        this.authzService = authzService;
        this.systemAlertRepository = systemAlertRepository;
        this.meterRegistry = meterRegistry;
        this.rabbitAdmin = rabbitAdmin;
        this.objectMapper = objectMapper;
        this.queueBacklogThreshold = queueBacklogThreshold;
        this.apiP95ThresholdMs = apiP95ThresholdMs;
    }

    public Map<String, Object> healthAlias() {
        return Map.of("status", "UP");
    }

    public DiagnosticsResponse diagnostics() {
        authzService.requireRole("ADMIN");
        int queueBacklog = currentQueueBacklog();
        double apiP95 = currentApiP95Ms();
        boolean alertTriggered = apiP95 > apiP95ThresholdMs || queueBacklog > queueBacklogThreshold;
        String recommendation = alertTriggered
                ? "Inspect queue consumers and slow API traces"
                : "System healthy";

        if (alertTriggered) {
            ensureAlert(queueBacklog, apiP95);
            log.warn("Diagnostics threshold exceeded queueBacklog={} p95Ms={} thresholds=({},{})",
                    queueBacklog, apiP95, queueBacklogThreshold, apiP95ThresholdMs);
        } else {
            log.info("Diagnostics healthy queueBacklog={} p95Ms={}", queueBacklog, apiP95);
        }
        return new DiagnosticsResponse(queueBacklog, apiP95, alertTriggered, recommendation);
    }

    public PageResponse<SystemAlertResponse> alerts(int page, int size) {
        authzService.requireRole("ADMIN");
        var data = systemAlertRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(page - 1, size));
        return new PageResponse<>(data.getContent().stream().map(this::toResponse).toList(), page, size, data.getTotalElements(), data.getTotalPages());
    }

    private SystemAlertResponse toResponse(SystemAlertEntity alert) {
        return new SystemAlertResponse(alert.getId(), alert.getAlertType(), alert.getSeverity(), alert.getStatus(),
                alert.getMessage(), alert.getDetailsJson(), alert.getCreatedAt());
    }

    private int currentQueueBacklog() {
        return queueDepth(RabbitConfig.NOTIFICATION_QUEUE)
                + queueDepth(RabbitConfig.WORKFLOW_QUEUE)
                + queueDepth(RabbitConfig.ESCALATION_QUEUE);
    }

    private int queueDepth(String queueName) {
        QueueInformation info = rabbitAdmin.getQueueInfo(queueName);
        return info == null ? 0 : info.getMessageCount();
    }

    private double currentApiP95Ms() {
        Timer timer = meterRegistry.find("http.server.requests").timer();
        if (timer == null || timer.count() == 0) {
            return 0.0;
        }
        double percentile = 0.0;
        for (var valueAtPercentile : timer.takeSnapshot().percentileValues()) {
            if (Math.abs(valueAtPercentile.percentile() - 0.95) < 0.001) {
                percentile = valueAtPercentile.value();
                break;
            }
        }
        if (percentile == 0.0) {
            percentile = timer.max(java.util.concurrent.TimeUnit.MILLISECONDS);
        }
        return percentile;
    }

    private void ensureAlert(int queueBacklog, double apiP95) {
        if (systemAlertRepository.existsByAlertTypeAndStatus("RUNTIME_PERFORMANCE", "OPEN")) {
            return;
        }
        SystemAlertEntity alert = new SystemAlertEntity();
        alert.setAlertType("RUNTIME_PERFORMANCE");
        alert.setSeverity("HIGH");
        alert.setStatus("OPEN");
        alert.setMessage("Runtime thresholds exceeded for queue backlog or API P95 latency");
        alert.setDetailsJson(toJson(Map.of(
                "queueBacklog", queueBacklog,
                "queueBacklogThreshold", queueBacklogThreshold,
                "apiP95Ms", apiP95,
                "apiP95ThresholdMs", apiP95ThresholdMs
        )));
        alert.setCreatedAt(OffsetDateTime.now());
        systemAlertRepository.save(alert);
    }

    private String toJson(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }
}
