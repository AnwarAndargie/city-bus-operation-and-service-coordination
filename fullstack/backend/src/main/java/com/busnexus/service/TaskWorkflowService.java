package com.busnexus.service;

import com.busnexus.common.AppException;
import com.busnexus.common.ErrorCode;
import com.busnexus.domain.TaskStatus;
import com.busnexus.dto.dispatcher.TaskDetailResponse;
import com.busnexus.dto.workflow.WorkflowTransitionResponse;
import com.busnexus.entity.TaskEntity;
import com.busnexus.entity.UserEntity;
import com.busnexus.entity.WorkflowInstanceEntity;
import com.busnexus.entity.WorkflowTransitionEntity;
import com.busnexus.mq.EventPublisher;
import com.busnexus.repository.TaskRepository;
import com.busnexus.repository.UserRepository;
import com.busnexus.repository.WorkflowInstanceRepository;
import com.busnexus.repository.WorkflowTransitionRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Service
public class TaskWorkflowService {

    private final TaskRepository taskRepository;
    private final WorkflowInstanceRepository workflowInstanceRepository;
    private final WorkflowTransitionRepository workflowTransitionRepository;
    private final UserRepository userRepository;
    private final EventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    public TaskWorkflowService(TaskRepository taskRepository,
                               WorkflowInstanceRepository workflowInstanceRepository,
                               WorkflowTransitionRepository workflowTransitionRepository,
                               UserRepository userRepository,
                               EventPublisher eventPublisher,
                               ObjectMapper objectMapper) {
        this.taskRepository = taskRepository;
        this.workflowInstanceRepository = workflowInstanceRepository;
        this.workflowTransitionRepository = workflowTransitionRepository;
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public TaskEntity createSystemTask(String category,
                                       String title,
                                       Map<String, Object> payload,
                                       Long submittedByUserId,
                                       String traceId) {
        OffsetDateTime now = OffsetDateTime.now();
        TaskEntity task = new TaskEntity();
        task.setCategory(category);
        task.setStatus(TaskStatus.PENDING.name());
        task.setTitle(title);
        task.setPayloadJson(toJson(payload));
        task.setSubmittedBy(submittedByUserId == null ? null : getUser(submittedByUserId));
        task.setSubmittedAt(now);
        task.setUpdatedAt(now);
        task.setDeadlineAt(now.plusHours(24));
        task.setEscalationAlertSent(false);
        TaskEntity savedTask = taskRepository.save(task);

        WorkflowInstanceEntity workflow = new WorkflowInstanceEntity();
        workflow.setTask(savedTask);
        workflow.setDefinitionCode(category);
        workflow.setStatus(TaskStatus.PENDING.name());
        workflow.setCreatedAt(now);
        workflow.setUpdatedAt(now);
        workflow.setDeadlineAt(savedTask.getDeadlineAt());
        WorkflowInstanceEntity savedWorkflow = workflowInstanceRepository.save(workflow);

        createTransition(savedWorkflow, "NEW", TaskStatus.PENDING.name(), "SYSTEM_CREATE", null,
                "System created approval task");
        eventPublisher.publishWorkflow("WORKFLOW_PENDING", traceId, Map.of(
                "taskId", savedTask.getId(),
                "workflowInstanceId", savedWorkflow.getId(),
                "category", category
        ));
        return savedTask;
    }

    @Transactional
    public TaskDetailResponse loadTaskDetail(Long taskId, Long actorUserId, String traceId) {
        TaskEntity task = findTask(taskId);
        if (TaskStatus.PENDING.name().equals(task.getStatus())) {
            moveToUnderReview(task, actorUserId, traceId, "Dispatcher opened task details");
        }
        return toTaskDetail(taskRepository.findById(taskId).orElseThrow(), workflowForTask(taskId));
    }

    @Transactional
    public void applyDecision(Long taskId, Long actorUserId, String action, String comment, String traceId) {
        TaskEntity task = findTask(taskId);
        WorkflowInstanceEntity workflow = workflowForTask(taskId);
        if (isTerminal(task.getStatus())) {
            throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.WORKFLOW_TRANSITION_INVALID,
                    "Task is already in a terminal state");
        }
        if (TaskStatus.PENDING.name().equals(task.getStatus())) {
            moveToUnderReview(task, actorUserId, traceId, "Dispatcher started review");
            workflow = workflowForTask(taskId);
        }
        String targetStatus = switch (action.toUpperCase()) {
            case "APPROVE" -> TaskStatus.APPROVED.name();
            case "REJECT" -> TaskStatus.REJECTED.name();
            case "RETURN" -> TaskStatus.RETURNED.name();
            default -> throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.WORKFLOW_TRANSITION_INVALID,
                    "Unsupported dispatcher action");
        };
        OffsetDateTime now = OffsetDateTime.now();
        task.setStatus(targetStatus);
        task.setUpdatedAt(now);
        taskRepository.save(task);

        workflow.setStatus(targetStatus);
        workflow.setUpdatedAt(now);
        workflowInstanceRepository.save(workflow);

        createTransition(workflow, TaskStatus.UNDER_REVIEW.name(), targetStatus, action.toUpperCase(), getUser(actorUserId), comment);
        eventPublisher.publishWorkflow("TASK_" + targetStatus, traceId, Map.of(
                "taskId", taskId,
                "workflowInstanceId", workflow.getId(),
                "comment", comment
        ));
    }

    public WorkflowInstanceEntity workflowForTask(Long taskId) {
        return workflowInstanceRepository.findFirstByTask_IdOrderByIdDesc(taskId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Workflow not found"));
    }

    private void moveToUnderReview(TaskEntity task, Long actorUserId, String traceId, String comment) {
        OffsetDateTime now = OffsetDateTime.now();
        task.setStatus(TaskStatus.UNDER_REVIEW.name());
        task.setUpdatedAt(now);
        taskRepository.save(task);

        WorkflowInstanceEntity workflow = workflowForTask(task.getId());
        workflow.setStatus(TaskStatus.UNDER_REVIEW.name());
        workflow.setUpdatedAt(now);
        workflowInstanceRepository.save(workflow);

        createTransition(workflow, TaskStatus.PENDING.name(), TaskStatus.UNDER_REVIEW.name(), "START_REVIEW", getUser(actorUserId), comment);
        eventPublisher.publishWorkflow("WORKFLOW_UNDER_REVIEW", traceId, Map.of(
                "taskId", task.getId(),
                "workflowInstanceId", workflow.getId()
        ));
    }

    private void createTransition(WorkflowInstanceEntity workflow,
                                  String fromState,
                                  String toState,
                                  String action,
                                  UserEntity actor,
                                  String comment) {
        WorkflowTransitionEntity transition = new WorkflowTransitionEntity();
        transition.setWorkflowInstance(workflow);
        transition.setFromState(fromState);
        transition.setToState(toState);
        transition.setAction(action);
        transition.setActorUser(actor);
        transition.setComment(comment);
        transition.setCreatedAt(OffsetDateTime.now());
        workflowTransitionRepository.save(transition);
    }

    private TaskEntity findTask(Long taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Task not found"));
    }

    private UserEntity getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "User not found"));
    }

    private boolean isTerminal(String status) {
        return TaskStatus.APPROVED.name().equals(status)
                || TaskStatus.REJECTED.name().equals(status)
                || TaskStatus.RETURNED.name().equals(status);
    }

    private TaskDetailResponse toTaskDetail(TaskEntity task, WorkflowInstanceEntity workflow) {
        List<WorkflowTransitionResponse> history = workflowTransitionRepository
                .findByWorkflowInstance_IdOrderByCreatedAtAsc(workflow.getId())
                .stream()
                .map(transition -> new WorkflowTransitionResponse(
                        transition.getId(),
                        transition.getFromState(),
                        transition.getToState(),
                        transition.getAction(),
                        transition.getComment(),
                        transition.getCreatedAt()))
                .toList();
        return new TaskDetailResponse(
                task.getId(),
                task.getCategory(),
                task.getStatus(),
                task.getTitle(),
                task.getPayloadJson(),
                task.getSubmittedAt(),
                task.getUpdatedAt(),
                task.getDeadlineAt(),
                workflow.getId(),
                workflow.getStatus(),
                history
        );
    }

    private String toJson(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR, "Failed to serialize task payload");
        }
    }
}
