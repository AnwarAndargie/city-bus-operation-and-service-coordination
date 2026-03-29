package com.busnexus.service;

import com.busnexus.entity.SystemAlertEntity;
import com.busnexus.mq.EventPublisher;
import com.busnexus.repository.SystemAlertRepository;
import com.busnexus.repository.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Component
public class WorkflowEscalationScheduler {

    private static final Logger log = LoggerFactory.getLogger(WorkflowEscalationScheduler.class);

    private final TaskRepository taskRepository;
    private final SystemAlertRepository systemAlertRepository;
    private final EventPublisher eventPublisher;

    public WorkflowEscalationScheduler(TaskRepository taskRepository,
                                       SystemAlertRepository systemAlertRepository,
                                       EventPublisher eventPublisher) {
        this.taskRepository = taskRepository;
        this.systemAlertRepository = systemAlertRepository;
        this.eventPublisher = eventPublisher;
    }

    @Scheduled(fixedDelay = 300000)
    public void scanTimeoutTasks() {
        OffsetDateTime threshold = OffsetDateTime.now();
        taskRepository.findByStatusInAndDeadlineAtBeforeAndEscalationAlertSentFalse(
                        List.of("PENDING", "UNDER_REVIEW"), threshold)
                .forEach(task -> {
                    task.setEscalationAlertSent(true);
                    taskRepository.save(task);
                    SystemAlertEntity alert = new SystemAlertEntity();
                    alert.setAlertType("TASK_TIMEOUT_ESCALATION");
                    alert.setSeverity("HIGH");
                    alert.setStatus("OPEN");
                    alert.setMessage("Task exceeded the 24 hour workflow limit");
                    alert.setDetailsJson("{\"taskId\":" + task.getId() + ",\"status\":\"" + task.getStatus() + "\"}");
                    alert.setCreatedAt(OffsetDateTime.now());
                    systemAlertRepository.save(alert);
                    log.warn("Workflow escalation triggered taskId={} status={}", task.getId(), task.getStatus());
                    eventPublisher.publishEscalation("TASK_TIMEOUT_ESCALATION", MDC.get("traceId"), Map.of("taskId", task.getId(), "status", task.getStatus()));
                });
    }
}
