package com.busnexus.controller;

import com.busnexus.common.ApiResponse;
import com.busnexus.common.PageResponse;
import com.busnexus.config.TraceIdFilter;
import com.busnexus.dto.integration.IntegrationImportRequest;
import com.busnexus.dto.integration.IntegrationJobResponse;
import com.busnexus.service.IntegrationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.slf4j.MDC;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/integration")
@Validated
public class IntegrationController {

    private final IntegrationService integrationService;

    public IntegrationController(IntegrationService integrationService) {
        this.integrationService = integrationService;
    }

    @PostMapping("/import")
    public ApiResponse<IntegrationJobResponse> importData(@Valid @RequestBody IntegrationImportRequest request) {
        return ApiResponse.ok("Integration import accepted", integrationService.importData(request), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @GetMapping("/jobs")
    public ApiResponse<PageResponse<IntegrationJobResponse>> jobs(@RequestParam(defaultValue = "1") @Min(1) int page,
                                                                  @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.ok("Integration jobs", integrationService.jobs(page, size), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @GetMapping("/jobs/{jobId}")
    public ApiResponse<IntegrationJobResponse> job(@PathVariable Long jobId) {
        return ApiResponse.ok("Integration job", integrationService.job(jobId), MDC.get(TraceIdFilter.TRACE_ID));
    }
}
