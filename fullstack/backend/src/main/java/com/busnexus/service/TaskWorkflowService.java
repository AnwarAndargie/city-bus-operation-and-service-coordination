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
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class TaskWorkflowService {

    private static final Logger log = LoggerFactory.getLogger(TaskWorkflowService.class);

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
        UserEntity actor = getUser(actorUserId);
        enforceAssignmentPolicy(task, actor);
        if (TaskStatus.PENDING.name().equals(task.getStatus())) {
            moveToUnderReview(task, actor, traceId, "Dispatcher opened task details");
        }
        return toTaskDetail(taskRepository.findById(taskId).orElseThrow(), workflowForTask(taskId));
    }

    @Transactional
    public void applyDecision(Long taskId, Long actorUserId, String action, String comment, String traceId) {
        TaskEntity task = findTask(taskId);
        UserEntity actor = getUser(actorUserId);
        enforceAssignmentPolicy(task, actor);
        WorkflowInstanceEntity workflow = workflowForTask(taskId);
        if (isTerminal(task.getStatus())) {
            throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.WORKFLOW_TRANSITION_INVALID,
                    "Task is already in a terminal state");
        }
        if (TaskStatus.PENDING.name().equals(task.getStatus())) {
            moveToUnderReview(task, actor, traceId, "Dispatcher started review");
            workflow = workflowForTask(taskId);
        }

        String normalizedAction = action.toUpperCase();
        Map<String, Object> payload = parsePayload(task.getPayloadJson());
        String targetStatus = switch (normalizedAction) {
            case "APPROVE" -> shouldBranchToReturned(payload) ? TaskStatus.RETURNED.name() : TaskStatus.APPROVED.name();
            case "REJECT" -> TaskStatus.REJECTED.name();
            case "RETURN" -> TaskStatus.RETURNED.name();
            default -> throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.WORKFLOW_TRANSITION_INVALID,
                    "Unsupported dispatcher action");
        };

        if ("APPROVE".equals(normalizedAction) && requiresJointApproval(payload)) {
            Set<Long> approvedByUserIds = approvedByUserIds(payload);
            if (approvedByUserIds.contains(actorUserId)) {
                throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.WORKFLOW_TRANSITION_INVALID,
                        "Dispatcher has already approved this task");
            }
            approvedByUserIds.add(actorUserId);
            int requiredApprovals = Math.max(2, intValue(payload.getOrDefault("requiredApprovals", 2)));
            int completedApprovals = approvedByUserIds.size();
            payload.put("approvedByUserIds", approvedByUserIds.stream().sorted().toList());
            payload.put("approvalsCompleted", completedApprovals);
            payload.put("requiredApprovals", requiredApprovals);
            task.setPayloadJson(toJson(payload));
            if (completedApprovals < requiredApprovals) {
                task.setStatus(TaskStatus.UNDER_REVIEW.name());
                task.setUpdatedAt(OffsetDateTime.now());
                taskRepository.save(task);
                workflow.setStatus(TaskStatus.UNDER_REVIEW.name());
                workflow.setUpdatedAt(OffsetDateTime.now());
                workflowInstanceRepository.save(workflow);
                createTransition(workflow, TaskStatus.UNDER_REVIEW.name(), TaskStatus.UNDER_REVIEW.name(),
                        "JOINT_APPROVE_PROGRESS", actor, withComment(comment,
                                "Joint approval progress " + completedApprovals + "/" + requiredApprovals));
                log.info("Task {} kept under review for joint approval progress={}/{}", taskId, completedApprovals, requiredApprovals);
                eventPublisher.publishWorkflow("WORKFLOW_JOINT_APPROVAL_PENDING", traceId, Map.of(
                        "taskId", taskId,
                        "workflowInstanceId", workflow.getId(),
                        "completedApprovals", completedApprovals,
                        "requiredApprovals", requiredApprovals
                ));
                return;
            }
        }

        String fromState = workflow.getStatus();
        OffsetDateTime now = OffsetDateTime.now();
        task.setStatus(targetStatus);
        task.setUpdatedAt(now);
        if (!payload.isEmpty()) {
            task.setPayloadJson(toJson(payload));
        }
        taskRepository.save(task);

        workflow.setStatus(targetStatus);
        workflow.setUpdatedAt(now);
        workflowInstanceRepository.save(workflow);

        String transitionAction = "APPROVE".equals(normalizedAction) && TaskStatus.RETURNED.name().equals(targetStatus)
                ? "AUTO_BRANCH_RETURN"
                : normalizedAction;
        createTransition(workflow, fromState, targetStatus, transitionAction, actor, comment);
        log.info("Task {} transitioned {} -> {} by userId={} action={}", taskId, fromState, targetStatus, actorUserId, transitionAction);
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

    private void moveToUnderReview(TaskEntity task, UserEntity actor, String traceId, String comment) {
        OffsetDateTime now = OffsetDateTime.now();
        task.setStatus(TaskStatus.UNDER_REVIEW.name());
        if (task.getAssignedTo() == null && !requiresJointApproval(parsePayload(task.getPayloadJson()))) {
            task.setAssignedTo(actor);
        }
        task.setUpdatedAt(now);
        taskRepository.save(task);

        WorkflowInstanceEntity workflow = workflowForTask(task.getId());
        workflow.setStatus(TaskStatus.UNDER_REVIEW.name());
        workflow.setUpdatedAt(now);
        workflowInstanceRepository.save(workflow);

        createTransition(workflow, TaskStatus.PENDING.name(), TaskStatus.UNDER_REVIEW.name(), "START_REVIEW", actor, comment);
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

    private void enforceAssignmentPolicy(TaskEntity task, UserEntity actor) {
        if (task.getAssignedTo() != null && !task.getAssignedTo().getId().equals(actor.getId())) {
            throw new AppException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
                    "Task is assigned to another dispatcher");
        }
    }

    private Map<String, Object> parsePayload(String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) {
            return new java.util.HashMap<>();
        }
        try {
            return new java.util.HashMap<>(objectMapper.readValue(payloadJson, new TypeReference<Map<String, Object>>() {}));
        } catch (Exception ex) {
            return new java.util.HashMap<>();
        }
    }

    private boolean requiresJointApproval(Map<String, Object> payload) {
        Object value = payload.get("requiresJointApproval");
        return value instanceof Boolean bool && bool;
    }

    private boolean shouldBranchToReturned(Map<String, Object> payload) {
        Object value = payload.get("abnormalCleaningDetected");
        return value instanceof Boolean bool && bool;
    }

    private int intValue(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        return Integer.parseInt(String.valueOf(value));
    }

    private Set<Long> approvedByUserIds(Map<String, Object> payload) {
        Object value = payload.get("approvedByUserIds");
        if (!(value instanceof List<?> rawList)) {
            return new LinkedHashSet<>();
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (Object item : rawList) {
            ids.add((long) intValue(item));
        }
        return ids;
    }

    private String withComment(String original, String extra) {
        if (original == null || original.isBlank()) {
            return extra;
        }
        return original + " | " + extra;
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
