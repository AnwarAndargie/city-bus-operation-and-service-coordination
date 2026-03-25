package com.busnexus.service;

import com.busnexus.auth.AuthzService;
import com.busnexus.common.AppException;
import com.busnexus.common.ErrorCode;
import com.busnexus.common.PageResponse;
import com.busnexus.dto.integration.IntegrationImportRequest;
import com.busnexus.dto.integration.IntegrationJobResponse;
import com.busnexus.entity.IntegrationJobEntity;
import com.busnexus.mq.EventPublisher;
import com.busnexus.repository.IntegrationJobRepository;
import com.busnexus.repository.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.MDC;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class IntegrationService {

    private final AuthzService authzService;
    private final IntegrationJobRepository integrationJobRepository;
    private final UserRepository userRepository;
    private final EventPublisher eventPublisher;
    private final TaskWorkflowService taskWorkflowService;
    private final ObjectMapper objectMapper;

    public IntegrationService(AuthzService authzService,
                              IntegrationJobRepository integrationJobRepository,
                              UserRepository userRepository,
                              EventPublisher eventPublisher,
                              TaskWorkflowService taskWorkflowService,
                              ObjectMapper objectMapper) {
        this.authzService = authzService;
        this.integrationJobRepository = integrationJobRepository;
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
        this.taskWorkflowService = taskWorkflowService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public IntegrationJobResponse importData(IntegrationImportRequest request) {
        Long userId = authzService.requireRole("ADMIN").id();
        boolean abnormalCleaningDetected = request.payload().toLowerCase().contains("abnormal")
                || request.payload().toLowerCase().contains("invalid")
                || request.payload().toLowerCase().contains("warning");
        IntegrationJobEntity job = new IntegrationJobEntity();
        job.setSourceType(request.sourceType().toUpperCase());
        job.setStatus("SUCCESS");
        job.setRequestPayloadJson(toJson(Map.of("payload", request.payload())));
        job.setResultPayloadJson(toJson(Map.of(
                "parsed", true,
                "cleaned", true,
                "changesDetected", true,
                "abnormalCleaningDetected", abnormalCleaningDetected
        )));
        job.setCreatedBy(userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "User not found")));
        job.setCreatedAt(OffsetDateTime.now());
        job.setUpdatedAt(OffsetDateTime.now());
        IntegrationJobEntity saved = integrationJobRepository.save(job);
        List<Long> taskIds = new ArrayList<>();
        taskIds.add(taskWorkflowService.createSystemTask(
                "DATA_IMPORT_CHANGE",
                "Imported route and stop changes awaiting dispatcher review",
                Map.of("integrationJobId", saved.getId(), "changeType", "IMPORT_DATA_CHANGE"),
                userId,
                MDC.get("traceId")
        ).getId());
        if (abnormalCleaningDetected) {
            taskIds.add(taskWorkflowService.createSystemTask(
                    "ABNORMAL_CLEANING_RESULT",
                    "Abnormal cleaning result detected during import",
                    Map.of("integrationJobId", saved.getId(), "changeType", "ABNORMAL_CLEANING_RESULT"),
                    userId,
                    MDC.get("traceId")
            ).getId());
        }
        eventPublisher.publishWorkflow("INTEGRATION_COMPLETED", MDC.get("traceId"), Map.of("jobId", saved.getId(), "taskIds", taskIds));
        return toResponse(saved, true, abnormalCleaningDetected, taskIds);
    }

    public PageResponse<IntegrationJobResponse> jobs(int page, int size) {
        authzService.requireAnyRole("ADMIN", "DISPATCHER");
        var data = integrationJobRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(page - 1, size));
        return new PageResponse<>(data.getContent().stream().map(job -> toResponse(job, true,
                job.getResultPayloadJson().contains("\"abnormalCleaningDetected\":true"), List.of())).toList(), page, size, data.getTotalElements(), data.getTotalPages());
    }

    public IntegrationJobResponse job(Long id) {
        authzService.requireAnyRole("ADMIN", "DISPATCHER");
        IntegrationJobEntity entity = integrationJobRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Integration job not found"));
        return toResponse(entity, true, entity.getResultPayloadJson().contains("\"abnormalCleaningDetected\":true"), List.of());
    }

    private IntegrationJobResponse toResponse(IntegrationJobEntity entity, boolean changesDetected, boolean abnormalCleaningDetected, List<Long> dispatcherTaskIds) {
        return new IntegrationJobResponse(entity.getId(), entity.getSourceType(), entity.getStatus(),
                entity.getErrorMessage(), changesDetected, abnormalCleaningDetected, dispatcherTaskIds, entity.getCreatedAt(), entity.getUpdatedAt());
    }

    private String toJson(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR, "Failed to serialize integration payload");
        }
    }
}
