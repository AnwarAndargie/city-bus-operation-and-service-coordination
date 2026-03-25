package com.busnexus.service;

import com.busnexus.auth.AuthzService;
import com.busnexus.common.PageResponse;
import com.busnexus.dto.system.DiagnosticsResponse;
import com.busnexus.dto.system.SystemAlertResponse;
import com.busnexus.entity.SystemAlertEntity;
import com.busnexus.repository.SystemAlertRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class SystemService {

    private final AuthzService authzService;
    private final SystemAlertRepository systemAlertRepository;

    public SystemService(AuthzService authzService, SystemAlertRepository systemAlertRepository) {
        this.authzService = authzService;
        this.systemAlertRepository = systemAlertRepository;
    }

    public Map<String, Object> healthAlias() {
        return Map.of("status", "UP");
    }

    public DiagnosticsResponse diagnostics() {
        authzService.requireRole("ADMIN");
        int queueBacklog = 0;
        double apiP95 = 120.0;
        boolean alertTriggered = apiP95 > 500 || queueBacklog > 1000;
        String recommendation = alertTriggered ? "Inspect queue consumers and slow API traces" : "System healthy";
        return new DiagnosticsResponse(queueBacklog, apiP95, alertTriggered, recommendation);
    }

    public PageResponse<SystemAlertResponse> alerts(int page, int size) {
        authzService.requireRole("ADMIN");
        var data = systemAlertRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(page - 1, size));
        return new PageResponse<>(data.getContent().stream().map(this::toResponse).toList(), page, size, data.getTotalElements(), data.getTotalPages());
    }

    private SystemAlertResponse toResponse(SystemAlertEntity alert) {
        return new SystemAlertResponse(alert.getId(), alert.getAlertType(), alert.getSeverity(), alert.getStatus(),
                alert.getMessage(), alert.getDetailsJson(), alert.getCreatedAt());
    }
}
