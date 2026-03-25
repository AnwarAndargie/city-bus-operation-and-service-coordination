package com.busnexus.service;

import com.busnexus.auth.AuthzService;
import com.busnexus.common.AppException;
import com.busnexus.common.ErrorCode;
import com.busnexus.dto.workflow.WorkflowInstanceResponse;
import com.busnexus.dto.workflow.WorkflowTransitionResponse;
import com.busnexus.entity.WorkflowInstanceEntity;
import com.busnexus.entity.WorkflowTransitionEntity;
import com.busnexus.repository.WorkflowInstanceRepository;
import com.busnexus.repository.WorkflowTransitionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class WorkflowService {

    private final AuthzService authzService;
    private final WorkflowInstanceRepository workflowInstanceRepository;
    private final WorkflowTransitionRepository workflowTransitionRepository;

    public WorkflowService(AuthzService authzService,
                           WorkflowInstanceRepository workflowInstanceRepository,
                           WorkflowTransitionRepository workflowTransitionRepository) {
        this.authzService = authzService;
        this.workflowInstanceRepository = workflowInstanceRepository;
        this.workflowTransitionRepository = workflowTransitionRepository;
    }

    public WorkflowInstanceResponse instance(Long instanceId) {
        authzService.requireRole("DISPATCHER");
        WorkflowInstanceEntity instance = workflowInstanceRepository.findById(instanceId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Workflow instance not found"));
        return toResponse(instance);
    }

    public List<WorkflowTransitionResponse> history(Long instanceId) {
        authzService.requireRole("DISPATCHER");
        return workflowTransitionRepository.findByWorkflowInstance_IdOrderByCreatedAtAsc(instanceId).stream()
                .map(this::toTransition)
                .toList();
    }

    private WorkflowInstanceResponse toResponse(WorkflowInstanceEntity instance) {
        return new WorkflowInstanceResponse(instance.getId(), instance.getTask().getId(), instance.getDefinitionCode(), instance.getStatus(), instance.getDeadlineAt(), instance.getUpdatedAt());
    }

    private WorkflowTransitionResponse toTransition(WorkflowTransitionEntity transition) {
        return new WorkflowTransitionResponse(transition.getId(), transition.getFromState(), transition.getToState(),
                transition.getAction(), transition.getComment(), transition.getCreatedAt());
    }
}
