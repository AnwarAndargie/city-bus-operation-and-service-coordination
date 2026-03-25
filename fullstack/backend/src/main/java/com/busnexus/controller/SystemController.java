package com.busnexus.controller;

import com.busnexus.common.ApiResponse;
import com.busnexus.common.PageResponse;
import com.busnexus.config.TraceIdFilter;
import com.busnexus.dto.system.DiagnosticsResponse;
import com.busnexus.dto.system.SystemAlertResponse;
import com.busnexus.service.SystemService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.slf4j.MDC;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/system")
@Validated
public class SystemController {

    private final SystemService systemService;

    public SystemController(SystemService systemService) {
        this.systemService = systemService;
    }

    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health() {
        return ApiResponse.ok("Health", systemService.healthAlias(), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @GetMapping("/diagnostics")
    public ApiResponse<DiagnosticsResponse> diagnostics() {
        return ApiResponse.ok("Diagnostics", systemService.diagnostics(), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @GetMapping("/alerts")
    public ApiResponse<PageResponse<SystemAlertResponse>> alerts(@RequestParam(defaultValue = "1") @Min(1) int page,
                                                                 @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.ok("System alerts", systemService.alerts(page, size), MDC.get(TraceIdFilter.TRACE_ID));
    }
}
