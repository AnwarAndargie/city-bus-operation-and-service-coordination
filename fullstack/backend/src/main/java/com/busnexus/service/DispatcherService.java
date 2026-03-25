package com.busnexus.service;

import com.busnexus.auth.AuthzService;
import com.busnexus.common.AppException;
import com.busnexus.common.ErrorCode;
import com.busnexus.common.PageResponse;
import com.busnexus.dto.dispatcher.TaskBatchRequest;
import com.busnexus.dto.dispatcher.TaskDetailResponse;
import com.busnexus.dto.dispatcher.TaskDecisionRequest;
import com.busnexus.dto.dispatcher.TaskItemResponse;
import com.busnexus.entity.TaskEntity;
import com.busnexus.repository.TaskRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DispatcherService {

    private final AuthzService authzService;
    private final TaskRepository taskRepository;
    private final TaskWorkflowService taskWorkflowService;

    public DispatcherService(AuthzService authzService, TaskRepository taskRepository, TaskWorkflowService taskWorkflowService) {
        this.authzService = authzService;
        this.taskRepository = taskRepository;
        this.taskWorkflowService = taskWorkflowService;
    }

    public PageResponse<TaskItemResponse> tasks(String category, String status, int page, int size) {
        authzService.requireRole("DISPATCHER");
        var data = taskRepository.findByCategoryContainingIgnoreCaseAndStatusContainingIgnoreCase(
                category == null ? "" : category,
                status == null ? "" : status,
                PageRequest.of(page - 1, size));
        List<TaskItemResponse> items = data.getContent().stream().map(this::toItem).toList();
        return new PageResponse<>(items, page, size, data.getTotalElements(), data.getTotalPages());
    }

    public TaskDetailResponse task(Long taskId) {
        Long userId = authzService.requireRole("DISPATCHER").id();
        return taskWorkflowService.loadTaskDetail(taskId, userId, "dispatcher-task-view");
    }

    @Transactional
    public void approve(Long taskId, TaskDecisionRequest request) {
        Long userId = authzService.requireRole("DISPATCHER").id();
        taskWorkflowService.applyDecision(taskId, userId, "APPROVE", request.comment(), "dispatcher-approve");
    }

    @Transactional
    public void reject(Long taskId, TaskDecisionRequest request) {
        Long userId = authzService.requireRole("DISPATCHER").id();
        taskWorkflowService.applyDecision(taskId, userId, "REJECT", request.comment(), "dispatcher-reject");
    }

    @Transactional
    public void returnTask(Long taskId, TaskDecisionRequest request) {
        Long userId = authzService.requireRole("DISPATCHER").id();
        taskWorkflowService.applyDecision(taskId, userId, "RETURN", request.comment(), "dispatcher-return");
    }

    @Transactional
    public void batch(TaskBatchRequest request) {
        Long userId = authzService.requireRole("DISPATCHER").id();
        for (Long id : request.taskIds()) {
            taskWorkflowService.applyDecision(id, userId, request.action(), request.comment(), "dispatcher-batch");
        }
    }

    private TaskItemResponse toItem(TaskEntity task) {
        return new TaskItemResponse(task.getId(), task.getCategory(), task.getStatus(), task.getTitle(), task.getSubmittedAt(), task.getUpdatedAt());
    }
}
