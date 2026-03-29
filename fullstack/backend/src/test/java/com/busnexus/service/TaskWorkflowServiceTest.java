package com.busnexus.service;

import com.busnexus.common.AppException;
import com.busnexus.entity.TaskEntity;
import com.busnexus.entity.UserEntity;
import com.busnexus.entity.WorkflowInstanceEntity;
import com.busnexus.entity.WorkflowTransitionEntity;
import com.busnexus.mq.EventPublisher;
import com.busnexus.repository.TaskRepository;
import com.busnexus.repository.UserRepository;
import com.busnexus.repository.WorkflowInstanceRepository;
import com.busnexus.repository.WorkflowTransitionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskWorkflowServiceTest {

    @Mock private TaskRepository taskRepository;
    @Mock private WorkflowInstanceRepository workflowInstanceRepository;
    @Mock private WorkflowTransitionRepository workflowTransitionRepository;
    @Mock private UserRepository userRepository;
    @Mock private EventPublisher eventPublisher;

    private TaskWorkflowService service;

    @BeforeEach
    void setUp() {
        service = new TaskWorkflowService(taskRepository, workflowInstanceRepository, workflowTransitionRepository,
                userRepository, eventPublisher, new ObjectMapper());
    }

    @Test
    void shouldCreateSystemTaskInPendingState() {
        UserEntity actor = user(5L);
        when(userRepository.findById(5L)).thenReturn(Optional.of(actor));
        when(taskRepository.save(any(TaskEntity.class))).thenAnswer(inv -> {
            TaskEntity task = inv.getArgument(0);
            setId(task, TaskEntity.class, 101L);
            return task;
        });
        when(workflowInstanceRepository.save(any(WorkflowInstanceEntity.class))).thenAnswer(inv -> {
            WorkflowInstanceEntity workflow = inv.getArgument(0);
            setId(workflow, WorkflowInstanceEntity.class, 201L);
            return workflow;
        });

        TaskEntity task = service.createSystemTask("DATA_IMPORT_CHANGE", "Review import", Map.of("jobId", 1), 5L, "trace-1");

        assertEquals("PENDING", task.getStatus());
        assertNotNull(task.getDeadlineAt());
        verify(workflowTransitionRepository).save(any(WorkflowTransitionEntity.class));
        verify(eventPublisher).publishWorkflow(eq("WORKFLOW_PENDING"), eq("trace-1"), any());
    }

    @Test
    void shouldApprovePendingTaskThroughUnderReview() {
        TaskEntity task = task(101L, "PENDING");
        WorkflowInstanceEntity workflow = workflow(task, "PENDING");
        when(taskRepository.findById(101L)).thenReturn(Optional.of(task));
        when(workflowInstanceRepository.findFirstByTask_IdOrderByIdDesc(101L)).thenReturn(Optional.of(workflow));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2L)));

        service.applyDecision(101L, 2L, "APPROVE", "approved", "trace-2");

        assertEquals("APPROVED", task.getStatus());
        assertEquals("APPROVED", workflow.getStatus());
        verify(workflowTransitionRepository, times(2)).save(any(WorkflowTransitionEntity.class));
    }

    @Test
    void shouldRejectInvalidTransitionAction() {
        TaskEntity task = task(101L, "UNDER_REVIEW");
        WorkflowInstanceEntity workflow = workflow(task, "UNDER_REVIEW");
        when(taskRepository.findById(101L)).thenReturn(Optional.of(task));
        when(workflowInstanceRepository.findFirstByTask_IdOrderByIdDesc(101L)).thenReturn(Optional.of(workflow));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2L)));

        assertThrows(AppException.class, () -> service.applyDecision(101L, 2L, "HOLD", "invalid", "trace-3"));
    }

    @Test
    void shouldRejectTask() {
        TaskEntity task = task(102L, "UNDER_REVIEW");
        WorkflowInstanceEntity workflow = workflow(task, "UNDER_REVIEW");
        when(taskRepository.findById(102L)).thenReturn(Optional.of(task));
        when(workflowInstanceRepository.findFirstByTask_IdOrderByIdDesc(102L)).thenReturn(Optional.of(workflow));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2L)));

        service.applyDecision(102L, 2L, "REJECT", "bad data", "trace-reject");

        assertEquals("REJECTED", task.getStatus());
        assertEquals("REJECTED", workflow.getStatus());
    }

    @Test
    void shouldReturnTaskForResubmission() {
        TaskEntity task = task(103L, "UNDER_REVIEW");
        WorkflowInstanceEntity workflow = workflow(task, "UNDER_REVIEW");
        when(taskRepository.findById(103L)).thenReturn(Optional.of(task));
        when(workflowInstanceRepository.findFirstByTask_IdOrderByIdDesc(103L)).thenReturn(Optional.of(workflow));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2L)));

        service.applyDecision(103L, 2L, "RETURN", "needs fixes", "trace-return");

        assertEquals("RETURNED", task.getStatus());
        assertEquals("RETURNED", workflow.getStatus());
    }

    @Test
    void shouldLoadTaskDetailAndMovePendingTaskToUnderReview() {
        TaskEntity task = task(101L, "PENDING");
        WorkflowInstanceEntity workflow = workflow(task, "PENDING");
        when(taskRepository.findById(101L)).thenReturn(Optional.of(task));
        when(workflowInstanceRepository.findFirstByTask_IdOrderByIdDesc(101L)).thenReturn(Optional.of(workflow));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2L)));
        when(workflowTransitionRepository.findByWorkflowInstance_IdOrderByCreatedAtAsc(201L)).thenReturn(java.util.List.of());

        var detail = service.loadTaskDetail(101L, 2L, "trace-4");

        assertEquals("UNDER_REVIEW", detail.status());
    }

    @Test
    void shouldKeepTaskUnderReviewUntilJointApprovalCompletes() {
        TaskEntity task = task(201L, "UNDER_REVIEW");
        task.setPayloadJson("{\"requiresJointApproval\":true,\"requiredApprovals\":2,\"approvalsCompleted\":0}");
        WorkflowInstanceEntity workflow = workflow(task, "UNDER_REVIEW");
        when(taskRepository.findById(201L)).thenReturn(Optional.of(task));
        when(workflowInstanceRepository.findFirstByTask_IdOrderByIdDesc(201L)).thenReturn(Optional.of(workflow));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2L)));

        service.applyDecision(201L, 2L, "APPROVE", "first approver", "trace-joint");

        assertEquals("UNDER_REVIEW", task.getStatus());
        assertTrue(task.getPayloadJson().contains("\"approvalsCompleted\":1"));
        assertTrue(task.getPayloadJson().contains("\"approvedByUserIds\":[2]"));
    }

    @Test
    void shouldRejectDuplicateApproverAndRequireDistinctDispatcherForJointApproval() {
        TaskEntity task = task(204L, "UNDER_REVIEW");
        task.setPayloadJson("{\"requiresJointApproval\":true,\"requiredApprovals\":2,\"approvalsCompleted\":0}");
        WorkflowInstanceEntity workflow = workflow(task, "UNDER_REVIEW");
        when(taskRepository.findById(204L)).thenReturn(Optional.of(task));
        when(workflowInstanceRepository.findFirstByTask_IdOrderByIdDesc(204L)).thenReturn(Optional.of(workflow));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2L)));
        when(userRepository.findById(3L)).thenReturn(Optional.of(user(3L)));

        service.applyDecision(204L, 2L, "APPROVE", "first", "trace-joint-dup");

        AppException duplicate = assertThrows(AppException.class,
                () -> service.applyDecision(204L, 2L, "APPROVE", "duplicate", "trace-joint-dup"));
        assertEquals("WORKFLOW_TRANSITION_INVALID", duplicate.getErrorCode());
        assertEquals("UNDER_REVIEW", task.getStatus());

        service.applyDecision(204L, 3L, "APPROVE", "second", "trace-joint-dup");
        assertEquals("APPROVED", task.getStatus());
    }

    @Test
    void shouldRouteAbnormalPayloadToReturnedOnApprove() {
        TaskEntity task = task(202L, "UNDER_REVIEW");
        task.setPayloadJson("{\"abnormalCleaningDetected\":true}");
        WorkflowInstanceEntity workflow = workflow(task, "UNDER_REVIEW");
        when(taskRepository.findById(202L)).thenReturn(Optional.of(task));
        when(workflowInstanceRepository.findFirstByTask_IdOrderByIdDesc(202L)).thenReturn(Optional.of(workflow));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2L)));

        service.applyDecision(202L, 2L, "APPROVE", "review complete", "trace-branch");

        assertEquals("RETURNED", task.getStatus());
    }

    @Test
    void shouldRejectDecisionWhenTaskAssignedToDifferentDispatcher() {
        TaskEntity task = task(203L, "UNDER_REVIEW");
        UserEntity assigned = user(7L);
        task.setAssignedTo(assigned);
        when(taskRepository.findById(203L)).thenReturn(Optional.of(task));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2L)));

        assertThrows(AppException.class, () -> service.applyDecision(203L, 2L, "APPROVE", "forbidden", "trace-forbidden"));
    }

    @Test
    void shouldRejectSecondDecisionWhenTaskAlreadyTerminal() {
        TaskEntity task = task(205L, "APPROVED");
        WorkflowInstanceEntity workflow = workflow(task, "APPROVED");
        when(taskRepository.findById(205L)).thenReturn(Optional.of(task));
        when(workflowInstanceRepository.findFirstByTask_IdOrderByIdDesc(205L)).thenReturn(Optional.of(workflow));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2L)));

        AppException ex = assertThrows(AppException.class,
                () -> service.applyDecision(205L, 2L, "REJECT", "late", "trace-terminal"));
        assertEquals("WORKFLOW_TRANSITION_INVALID", ex.getErrorCode());
    }

    private TaskEntity task(Long id, String status) {
        TaskEntity task = new TaskEntity();
        setId(task, TaskEntity.class, id);
        task.setCategory("DATA_IMPORT_CHANGE");
        task.setStatus(status);
        task.setTitle("Review import");
        task.setPayloadJson("{}");
        task.setSubmittedAt(OffsetDateTime.now().minusHours(1));
        task.setUpdatedAt(OffsetDateTime.now().minusMinutes(5));
        task.setDeadlineAt(OffsetDateTime.now().plusHours(23));
        return task;
    }

    private WorkflowInstanceEntity workflow(TaskEntity task, String status) {
        WorkflowInstanceEntity workflow = new WorkflowInstanceEntity();
        setId(workflow, WorkflowInstanceEntity.class, 201L);
        workflow.setTask(task);
        workflow.setDefinitionCode(task.getCategory());
        workflow.setStatus(status);
        workflow.setCreatedAt(OffsetDateTime.now().minusHours(1));
        workflow.setUpdatedAt(OffsetDateTime.now().minusMinutes(5));
        workflow.setDeadlineAt(OffsetDateTime.now().plusHours(23));
        return workflow;
    }

    private UserEntity user(Long id) {
        UserEntity user = new UserEntity();
        setId(user, UserEntity.class, id);
        user.setUsername("user" + id);
        user.setPasswordHash("x");
        user.setEnabled(true);
        user.setCreatedAt(OffsetDateTime.now());
        user.setUpdatedAt(OffsetDateTime.now());
        return user;
    }

    private void setId(Object target, Class<?> type, Long value) {
        try {
            var field = type.getDeclaredField("id");
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }
    }
}
