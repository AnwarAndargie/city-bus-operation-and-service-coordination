package com.busnexus.system;

import com.busnexus.common.ApiResponse;
import com.busnexus.config.TraceIdFilter;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/system")
public class SystemStatusController {

    private final SystemStatusService systemStatusService;

    public SystemStatusController(SystemStatusService systemStatusService) {
        this.systemStatusService = systemStatusService;
    }

    @GetMapping("/status")
    public ApiResponse<Map<String, Object>> status() {
        String traceId = MDC.get(TraceIdFilter.TRACE_ID);
        return ApiResponse.ok("System bootstrap status", systemStatusService.status(), traceId);
    }
}
