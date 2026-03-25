package com.busnexus.controller;

import com.busnexus.common.ApiResponse;
import com.busnexus.config.TraceIdFilter;
import com.busnexus.dto.admin.DictionaryRequest;
import com.busnexus.dto.admin.SortingWeightsRequest;
import com.busnexus.dto.admin.TemplateRequest;
import com.busnexus.entity.FieldDictionaryEntity;
import com.busnexus.entity.MessageTemplateEntity;
import com.busnexus.entity.SortingRuleWeightEntity;
import com.busnexus.service.AdminService;
import jakarta.validation.Valid;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/templates")
    public ApiResponse<List<MessageTemplateEntity>> templates() {
        return ApiResponse.ok("Templates", adminService.templates(), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @PostMapping("/templates")
    public ApiResponse<MessageTemplateEntity> createTemplate(@Valid @RequestBody TemplateRequest request) {
        return ApiResponse.ok("Template created", adminService.createTemplate(request), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @PutMapping("/templates/{templateId}")
    public ApiResponse<MessageTemplateEntity> updateTemplate(@PathVariable Long templateId, @Valid @RequestBody TemplateRequest request) {
        return ApiResponse.ok("Template updated", adminService.updateTemplate(templateId, request), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @DeleteMapping("/templates/{templateId}")
    public ApiResponse<Void> deleteTemplate(@PathVariable Long templateId) {
        adminService.deleteTemplate(templateId);
        return ApiResponse.ok("Template deleted", null, MDC.get(TraceIdFilter.TRACE_ID));
    }

    @GetMapping("/sorting-weights")
    public ApiResponse<List<SortingRuleWeightEntity>> sortingWeights() {
        return ApiResponse.ok("Sorting weights", adminService.sortingWeights(), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @PutMapping("/sorting-weights")
    public ApiResponse<SortingRuleWeightEntity> updateSortingWeights(@Valid @RequestBody SortingWeightsRequest request) {
        return ApiResponse.ok("Sorting weights updated", adminService.updateSortingWeights(request), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @GetMapping("/dictionaries")
    public ApiResponse<List<FieldDictionaryEntity>> dictionaries() {
        return ApiResponse.ok("Dictionaries", adminService.dictionaries(), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @PostMapping("/dictionaries")
    public ApiResponse<FieldDictionaryEntity> createDictionary(@Valid @RequestBody DictionaryRequest request) {
        return ApiResponse.ok("Dictionary created", adminService.createDictionary(request), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @PutMapping("/dictionaries/{dictionaryId}")
    public ApiResponse<FieldDictionaryEntity> updateDictionary(@PathVariable Long dictionaryId,
                                                                @Valid @RequestBody DictionaryRequest request) {
        return ApiResponse.ok("Dictionary updated", adminService.updateDictionary(dictionaryId, request), MDC.get(TraceIdFilter.TRACE_ID));
    }

    @DeleteMapping("/dictionaries/{dictionaryId}")
    public ApiResponse<Void> deleteDictionary(@PathVariable Long dictionaryId) {
        adminService.deleteDictionary(dictionaryId);
        return ApiResponse.ok("Dictionary deleted", null, MDC.get(TraceIdFilter.TRACE_ID));
    }
}
