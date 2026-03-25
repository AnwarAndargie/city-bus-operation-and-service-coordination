package com.busnexus.controller;

import com.busnexus.common.ApiResponse;
import com.busnexus.common.PageResponse;
import com.busnexus.config.TraceIdFilter;
import com.busnexus.dto.dispatcher.TaskBatchRequest;
import com.busnexus.dto.dispatcher.TaskDetailResponse;
import com.busnexus.dto.dispatcher.TaskDecisionRequest;
import com.busnexus.dto.dispatcher.TaskItemResponse;
import com.busnexus.service.DispatcherService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.slf4j.MDC;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/dispatcher")
@Validated
public class DispatcherController {

    private final DispatcherService dispatcherService;

    public DispatcherController(DispatcherService dispatcherService) {
        this.dispatcherService = dispatcherService;
    }

    @GetMapping("/tasks")
    public ApiResponse<PageResponse<TaskItemResponse>> tasks(@RequestParam(required = false) String category,
                                                             @RequestParam(required = false) String status,
                                                             @RequestParam(defaultValue = "1") @Min(1) int page,
                                                             @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.ok("Tasks", dispatcherService.tasks(category, status, page, size), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @GetMapping("/tasks/{taskId}")
    public ApiResponse<TaskDetailResponse> task(@PathVariable Long taskId) {
        return ApiResponse.ok("Task", dispatcherService.task(taskId), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @PostMapping("/tasks/{taskId}/approve")
    public ApiResponse<Void> approve(@PathVariable Long taskId, @Valid @RequestBody TaskDecisionRequest request) {
        dispatcherService.approve(taskId, request);
        return ApiResponse.ok("Task approved", null, MDC.get(TraceIdFilter.TRACE_ID));
    }

    @PostMapping("/tasks/{taskId}/reject")
    public ApiResponse<Void> reject(@PathVariable Long taskId, @Valid @RequestBody TaskDecisionRequest request) {
        dispatcherService.reject(taskId, request);
        return ApiResponse.ok("Task rejected", null, MDC.get(TraceIdFilter.TRACE_ID));
    }

    @PostMapping("/tasks/{taskId}/return")
    public ApiResponse<Void> returnTask(@PathVariable Long taskId, @Valid @RequestBody TaskDecisionRequest request) {
        dispatcherService.returnTask(taskId, request);
        return ApiResponse.ok("Task returned", null, MDC.get(TraceIdFilter.TRACE_ID));
    }

    @PostMapping("/tasks/batch")
    public ApiResponse<Void> batch(@Valid @RequestBody TaskBatchRequest request) {
        dispatcherService.batch(request);
        return ApiResponse.ok("Batch operation completed", null, MDC.get(TraceIdFilter.TRACE_ID));
    }
}
