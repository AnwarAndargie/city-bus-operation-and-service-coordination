package com.busnexus.controller;

import com.busnexus.common.ApiResponse;
import com.busnexus.config.TraceIdFilter;
import com.busnexus.dto.workflow.WorkflowInstanceResponse;
import com.busnexus.dto.workflow.WorkflowTransitionResponse;
import com.busnexus.service.WorkflowService;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/dispatcher/workflows")
public class WorkflowController {

    private final WorkflowService workflowService;

    public WorkflowController(WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @GetMapping("/instances/{instanceId}")
    public ApiResponse<WorkflowInstanceResponse> instance(@PathVariable Long instanceId) {
        return ApiResponse.ok("Workflow instance", workflowService.instance(instanceId), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @GetMapping("/instances/{instanceId}/history")
    public ApiResponse<List<WorkflowTransitionResponse>> history(@PathVariable Long instanceId) {
        return ApiResponse.ok("Workflow history", workflowService.history(instanceId), MDC.get(TraceIdFilter.TRACE_ID));
    }
}
