package com.busnexus.service;

import com.busnexus.entity.TaskEntity;
import com.busnexus.mq.EventPublisher;
import com.busnexus.repository.SystemAlertRepository;
import com.busnexus.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WorkflowEscalationSchedulerTest {

    @Mock private TaskRepository taskRepository;
    @Mock private SystemAlertRepository systemAlertRepository;
    @Mock private EventPublisher eventPublisher;

    private WorkflowEscalationScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new WorkflowEscalationScheduler(taskRepository, systemAlertRepository, eventPublisher);
    }

    @Test
    void shouldCreateEscalationAlertForExpiredTasks() {
        TaskEntity task = new TaskEntity();
        task.setCategory("DATA_IMPORT_CHANGE");
        task.setStatus("PENDING");
        task.setDeadlineAt(OffsetDateTime.now().minusMinutes(1));

        try {
            var field = TaskEntity.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(task, 101L);
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }

        when(taskRepository.findByStatusInAndDeadlineAtBeforeAndEscalationAlertSentFalse(any(), any())).thenReturn(List.of(task));

        scheduler.scanTimeoutTasks();

        verify(systemAlertRepository).save(any());
        verify(taskRepository).save(task);
        verify(eventPublisher).publishEscalation(eq("TASK_TIMEOUT_ESCALATION"), any(), any());
    }
}
