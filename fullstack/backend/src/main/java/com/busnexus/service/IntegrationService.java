package com.busnexus.service;

import com.busnexus.auth.AuthzService;
import com.busnexus.common.AppException;
import com.busnexus.common.ErrorCode;
import com.busnexus.common.PageResponse;
import com.busnexus.dto.integration.IntegrationImportRequest;
import com.busnexus.dto.integration.IntegrationJobResponse;
import com.busnexus.entity.CleaningAuditLogEntity;
import com.busnexus.entity.FieldMappingVersionEntity;
import com.busnexus.entity.IntegrationJobEntity;
import com.busnexus.entity.UserEntity;
import com.busnexus.mq.EventPublisher;
import com.busnexus.repository.CleaningAuditLogRepository;
import com.busnexus.repository.CleaningRuleRepository;
import com.busnexus.repository.FieldDictionaryRepository;
import com.busnexus.repository.FieldMappingVersionRepository;
import com.busnexus.repository.IntegrationJobRepository;
import com.busnexus.repository.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class IntegrationService {

    private static final Logger log = LoggerFactory.getLogger(IntegrationService.class);
    private static final Pattern HTML_ROW_PATTERN = Pattern.compile("(?is)<tr[^>]*>(.*?)</tr>");
    private static final Pattern HTML_CELL_PATTERN = Pattern.compile("(?is)<t[dh][^>]*>(.*?)</t[dh]>");

    private final AuthzService authzService;
    private final IntegrationJobRepository integrationJobRepository;
    private final UserRepository userRepository;
    private final EventPublisher eventPublisher;
    private final TaskWorkflowService taskWorkflowService;
    private final ObjectMapper objectMapper;
    private final DataStandardizationService dataStandardizationService;
    private final FieldDictionaryRepository fieldDictionaryRepository;
    private final CleaningRuleRepository cleaningRuleRepository;
    private final FieldMappingVersionRepository fieldMappingVersionRepository;
    private final CleaningAuditLogRepository cleaningAuditLogRepository;

    public IntegrationService(AuthzService authzService,
                              IntegrationJobRepository integrationJobRepository,
                              UserRepository userRepository,
                              EventPublisher eventPublisher,
                              TaskWorkflowService taskWorkflowService,
                              ObjectMapper objectMapper,
                              DataStandardizationService dataStandardizationService,
                              FieldDictionaryRepository fieldDictionaryRepository,
                              CleaningRuleRepository cleaningRuleRepository,
                              FieldMappingVersionRepository fieldMappingVersionRepository,
                              CleaningAuditLogRepository cleaningAuditLogRepository) {
        this.authzService = authzService;
        this.integrationJobRepository = integrationJobRepository;
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
        this.taskWorkflowService = taskWorkflowService;
        this.objectMapper = objectMapper;
        this.dataStandardizationService = dataStandardizationService;
        this.fieldDictionaryRepository = fieldDictionaryRepository;
        this.cleaningRuleRepository = cleaningRuleRepository;
        this.fieldMappingVersionRepository = fieldMappingVersionRepository;
        this.cleaningAuditLogRepository = cleaningAuditLogRepository;
    }

    @Transactional
    public IntegrationJobResponse importData(IntegrationImportRequest request) {
        Long userId = authzService.requireRole("ADMIN").id();
        UserEntity actor = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "User not found"));

        IntegrationJobEntity job = new IntegrationJobEntity();
        job.setSourceType(request.sourceType().toUpperCase());
        job.setStatus("PARSING");
        job.setRequestPayloadJson(toJson(Map.of("payload", request.payload())));
        job.setResultPayloadJson(toJson(Map.of("parsed", false)));
        job.setCreatedBy(actor);
        job.setCreatedAt(OffsetDateTime.now());
        job.setUpdatedAt(OffsetDateTime.now());
        IntegrationJobEntity saved = integrationJobRepository.save(job);

        try {
            List<Map<String, String>> parsedRecords = parseImportPayload(saved.getSourceType(), request.payload());
            if (parsedRecords.isEmpty()) {
                throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.INTEGRATION_PARSE_ERROR,
                        "Import payload did not contain any parseable records");
            }
            FieldMappingVersionEntity mappingVersion = createMappingVersion(saved, parsedRecords.getFirst());
            CleaningSummary cleaningSummary = applyCleaningAndAudit(saved, parsedRecords);

            saved.setStatus("SUCCESS");
            saved.setResultPayloadJson(toJson(Map.of(
                    "parsed", true,
                    "recordCount", parsedRecords.size(),
                    "mappingVersion", mappingVersion.getVersionNo(),
                    "changesDetected", true,
                    "abnormalCleaningDetected", cleaningSummary.abnormalCleaningDetected(),
                    "normalizedFieldCount", cleaningSummary.normalizedFieldCount(),
                    "nullFilledFieldCount", cleaningSummary.nullFilledFieldCount(),
                    "invalidFieldCount", cleaningSummary.invalidFieldCount()
            )));
            saved.setUpdatedAt(OffsetDateTime.now());
            integrationJobRepository.save(saved);

            List<Long> taskIds = createDispatcherTasks(saved, userId, cleaningSummary.abnormalCleaningDetected());
            log.info("Integration job completed id={} sourceType={} records={} mappingVersion={} abnormal={}",
                    saved.getId(), saved.getSourceType(), parsedRecords.size(), mappingVersion.getVersionNo(),
                    cleaningSummary.abnormalCleaningDetected());
            eventPublisher.publishWorkflow("INTEGRATION_COMPLETED", MDC.get("traceId"),
                    Map.of("jobId", saved.getId(), "taskIds", taskIds, "mappingVersion", mappingVersion.getVersionNo()));
            return toResponse(saved, true, cleaningSummary.abnormalCleaningDetected(), taskIds);
        } catch (AppException ex) {
            markJobFailed(saved, ex.getMessage());
            log.warn("Integration job failed id={} reason={}", saved.getId(), ex.getMessage());
            throw ex;
        } catch (Exception ex) {
            markJobFailed(saved, "Unexpected integration failure");
            log.error("Integration job failed id={} due to unexpected error", saved.getId(), ex);
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR,
                    "Failed to complete integration import");
        }
    }

    private List<Long> createDispatcherTasks(IntegrationJobEntity saved, Long userId, boolean abnormalCleaningDetected) {
        List<Long> taskIds = new ArrayList<>();
        taskIds.add(taskWorkflowService.createSystemTask(
                "DATA_IMPORT_CHANGE",
                "Imported route and stop changes awaiting dispatcher review",
                Map.of(
                        "integrationJobId", saved.getId(),
                        "changeType", "IMPORT_DATA_CHANGE",
                        "requiresJointApproval", true,
                        "requiredApprovals", 2,
                        "approvalsCompleted", 0
                ),
                userId,
                MDC.get("traceId")
        ).getId());
        if (abnormalCleaningDetected) {
            taskIds.add(taskWorkflowService.createSystemTask(
                    "ABNORMAL_CLEANING_RESULT",
                    "Abnormal cleaning result detected during import",
                    Map.of(
                            "integrationJobId", saved.getId(),
                            "changeType", "ABNORMAL_CLEANING_RESULT",
                            "requiresJointApproval", true,
                            "requiredApprovals", 2,
                            "approvalsCompleted", 0,
                            "abnormalCleaningDetected", true
                    ),
                    userId,
                    MDC.get("traceId")
            ).getId());
        }
        return taskIds;
    }

    public PageResponse<IntegrationJobResponse> jobs(int page, int size) {
        authzService.requireAnyRole("ADMIN", "DISPATCHER");
        var data = integrationJobRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(page - 1, size));
        return new PageResponse<>(data.getContent().stream().map(job -> toResponse(job, true,
                readAbnormalFlag(job), List.of())).toList(), page, size, data.getTotalElements(), data.getTotalPages());
    }

    public IntegrationJobResponse job(Long id) {
        authzService.requireAnyRole("ADMIN", "DISPATCHER");
        IntegrationJobEntity entity = integrationJobRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Integration job not found"));
        return toResponse(entity, true, readAbnormalFlag(entity), List.of());
    }

    private boolean readAbnormalFlag(IntegrationJobEntity entity) {
        try {
            JsonNode root = objectMapper.readTree(entity.getResultPayloadJson());
            return root.path("abnormalCleaningDetected").asBoolean(false);
        } catch (Exception ex) {
            return false;
        }
    }

    private List<Map<String, String>> parseImportPayload(String sourceType, String payload) {
        return switch (sourceType.toUpperCase(Locale.ROOT)) {
            case "JSON" -> parseJsonPayload(payload);
            case "HTML" -> parseHtmlPayload(payload);
            default -> throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "sourceType must be HTML or JSON");
        };
    }

    private List<Map<String, String>> parseJsonPayload(String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            JsonNode recordsNode = root;
            if (root.isObject()) {
                if (root.has("records")) {
                    recordsNode = root.get("records");
                } else if (root.has("data")) {
                    recordsNode = root.get("data");
                } else {
                    recordsNode = root.isArray() ? root : objectMapper.createArrayNode().add(root);
                }
            }

            List<Map<String, String>> parsed = new ArrayList<>();
            if (recordsNode.isArray()) {
                for (JsonNode record : recordsNode) {
                    parsed.add(extractRecord(record));
                }
            }
            return parsed.stream().filter(record -> !record.isEmpty()).toList();
        } catch (Exception ex) {
            throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.INTEGRATION_PARSE_ERROR,
                    "Invalid JSON integration payload");
        }
    }

    private List<Map<String, String>> parseHtmlPayload(String payload) {
        List<Map<String, String>> parsed = new ArrayList<>();
        Matcher rowMatcher = HTML_ROW_PATTERN.matcher(payload);
        while (rowMatcher.find()) {
            String row = rowMatcher.group(1);
            List<String> cells = new ArrayList<>();
            Matcher cellMatcher = HTML_CELL_PATTERN.matcher(row);
            while (cellMatcher.find()) {
                cells.add(stripTags(cellMatcher.group(1)));
            }
            if (cells.size() >= 3) {
                Map<String, String> record = new HashMap<>();
                record.put("routeNumber", cells.get(0));
                record.put("routeName", cells.size() > 1 ? cells.get(1) : null);
                record.put("stopName", cells.size() > 2 ? cells.get(2) : null);
                record.put("address", cells.size() > 3 ? cells.get(3) : null);
                record.put("apartmentType", cells.size() > 4 ? cells.get(4) : null);
                record.put("area", cells.size() > 5 ? cells.get(5) : null);
                record.put("price", cells.size() > 6 ? cells.get(6) : null);
                parsed.add(record);
            }
        }
        if (parsed.isEmpty()) {
            throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.INTEGRATION_PARSE_ERROR,
                    "Invalid HTML integration payload");
        }
        return parsed;
    }

    private String stripTags(String value) {
        return value.replaceAll("<[^>]+>", "").replace("&nbsp;", " ").trim();
    }

    private Map<String, String> extractRecord(JsonNode record) {
        if (!record.isObject()) {
            return Map.of();
        }
        Map<String, String> mapped = new HashMap<>();
        mapped.put("routeNumber", readFirst(record, "routeNumber", "route", "route_no"));
        mapped.put("routeName", readFirst(record, "routeName", "route_name"));
        mapped.put("stopName", readFirst(record, "stopName", "stop", "stop_name"));
        mapped.put("stopNamePinyin", readFirst(record, "stopNamePinyin", "stop_name_pinyin"));
        mapped.put("address", readFirst(record, "address", "stopAddress"));
        mapped.put("residentialAreaName", readFirst(record, "residentialAreaName", "residential_area_name"));
        mapped.put("apartmentType", readFirst(record, "apartmentType", "apartment_type"));
        mapped.put("area", readFirst(record, "area", "area_m2"));
        mapped.put("price", readFirst(record, "price", "price_yuan_month"));
        return mapped;
    }

    private String readFirst(JsonNode node, String... keys) {
        for (String key : keys) {
            if (node.has(key) && !node.get(key).isNull()) {
                return node.get(key).asText();
            }
        }
        return null;
    }

    private FieldMappingVersionEntity createMappingVersion(IntegrationJobEntity job, Map<String, String> sampleRecord) {
        int nextVersion = fieldMappingVersionRepository.findTopBySourceTypeOrderByVersionNoDesc(job.getSourceType())
                .map(FieldMappingVersionEntity::getVersionNo)
                .orElse(0) + 1;
        FieldMappingVersionEntity version = new FieldMappingVersionEntity();
        version.setIntegrationJob(job);
        version.setSourceType(job.getSourceType());
        version.setVersionNo(nextVersion);
        version.setMappingJson(toJson(Map.of(
                "routeNumber", resolveSourceField(sampleRecord, "routeNumber"),
                "routeName", resolveSourceField(sampleRecord, "routeName"),
                "stopName", resolveSourceField(sampleRecord, "stopName"),
                "address", resolveSourceField(sampleRecord, "address"),
                "residentialAreaName", resolveSourceField(sampleRecord, "residentialAreaName"),
                "apartmentType", resolveSourceField(sampleRecord, "apartmentType"),
                "area", resolveSourceField(sampleRecord, "area"),
                "price", resolveSourceField(sampleRecord, "price")
        )));
        version.setCreatedAt(OffsetDateTime.now());
        return fieldMappingVersionRepository.save(version);
    }

    private String resolveSourceField(Map<String, String> sampleRecord, String canonical) {
        return sampleRecord.containsKey(canonical) ? canonical : "<missing>";
    }

    private CleaningSummary applyCleaningAndAudit(IntegrationJobEntity job, List<Map<String, String>> parsedRecords) {
        int normalized = 0;
        int nullFilled = 0;
        int invalid = 0;
        boolean abnormal = false;

        for (Map<String, String> record : parsedRecords) {
            NormalizationResult stopName = normalizeTextField(record.get("stopName"), "stopName");
            saveCleaningAudit(job, "stopName", record.get("stopName"), stopName.normalizedValue(), stopName.sourceStatus(), "STOP_NAME_NORMALIZE");
            normalized += "NORMALIZED".equals(stopName.sourceStatus()) ? 1 : 0;
            nullFilled += "NULL_FILLED".equals(stopName.sourceStatus()) ? 1 : 0;

            NormalizationResult address = normalizeTextField(record.get("address"), "address");
            saveCleaningAudit(job, "address", record.get("address"), address.normalizedValue(), address.sourceStatus(), "ADDRESS_NORMALIZE");
            normalized += "NORMALIZED".equals(address.sourceStatus()) ? 1 : 0;
            nullFilled += "NULL_FILLED".equals(address.sourceStatus()) ? 1 : 0;

            NormalizationResult residentialAreaName = normalizeTextField(record.get("residentialAreaName"), "residentialAreaName");
            saveCleaningAudit(job, "residentialAreaName", record.get("residentialAreaName"),
                    residentialAreaName.normalizedValue(), residentialAreaName.sourceStatus(), "RESIDENTIAL_AREA_NORMALIZE");
            normalized += "NORMALIZED".equals(residentialAreaName.sourceStatus()) ? 1 : 0;
            nullFilled += "NULL_FILLED".equals(residentialAreaName.sourceStatus()) ? 1 : 0;

            NormalizationResult apartmentType = normalizeApartmentType(record.get("apartmentType"));
            saveCleaningAudit(job, "apartmentType", record.get("apartmentType"), apartmentType.normalizedValue(), apartmentType.sourceStatus(), "APARTMENT_TYPE_DICTIONARY");
            normalized += "NORMALIZED".equals(apartmentType.sourceStatus()) ? 1 : 0;
            nullFilled += "NULL_FILLED".equals(apartmentType.sourceStatus()) ? 1 : 0;

            try {
                String areaNormalized = Optional.ofNullable(dataStandardizationService.normalizeAreaToSquareMeters(record.get("area")))
                        .map(String::valueOf)
                        .orElse(null);
                String areaStatus = areaNormalized == null ? "NULL_FILLED" : "NORMALIZED";
                saveCleaningAudit(job, "area", record.get("area"), areaNormalized, areaStatus, ruleCodeFor("area"));
                normalized += areaNormalized == null ? 0 : 1;
                nullFilled += areaNormalized == null ? 1 : 0;
            } catch (AppException ex) {
                saveCleaningAudit(job, "area", record.get("area"), null, "INVALID", ruleCodeFor("area"));
                invalid++;
                abnormal = true;
            }

            try {
                String priceNormalized = Optional.ofNullable(dataStandardizationService.normalizePriceToYuanPerMonth(record.get("price")))
                        .map(String::valueOf)
                        .orElse(null);
                String priceStatus = priceNormalized == null ? "NULL_FILLED" : "NORMALIZED";
                saveCleaningAudit(job, "price", record.get("price"), priceNormalized, priceStatus, ruleCodeFor("price"));
                normalized += priceNormalized == null ? 0 : 1;
                nullFilled += priceNormalized == null ? 1 : 0;
            } catch (AppException ex) {
                saveCleaningAudit(job, "price", record.get("price"), null, "INVALID", ruleCodeFor("price"));
                invalid++;
                abnormal = true;
            }

            String rawJoined = String.valueOf(record).toLowerCase(Locale.ROOT);
            if (rawJoined.contains("abnormal") || rawJoined.contains("warning") || rawJoined.contains("invalid")) {
                abnormal = true;
            }
            if (!"ORIGINAL".equals(stopName.sourceStatus()) || !"ORIGINAL".equals(address.sourceStatus())
                    || !"ORIGINAL".equals(residentialAreaName.sourceStatus())
                    || !"ORIGINAL".equals(apartmentType.sourceStatus())) {
                abnormal = true;
            }
        }
        return new CleaningSummary(normalized, nullFilled, invalid, abnormal);
    }

    private NormalizationResult normalizeTextField(String rawValue, String fieldName) {
        String normalized = dataStandardizationService.normalizeMissingValue(rawValue);
        if (normalized == null) {
            return new NormalizationResult(null, "NULL_FILLED");
        }
        if (rawValue == null || normalized.equals(rawValue.trim())) {
            return new NormalizationResult(normalized, "ORIGINAL");
        }
        return new NormalizationResult(normalized, "NORMALIZED");
    }

    private NormalizationResult normalizeApartmentType(String rawValue) {
        String normalized = dataStandardizationService.normalizeMissingValue(rawValue);
        if (normalized == null) {
            return new NormalizationResult(null, "NULL_FILLED");
        }
        String key = normalized.toUpperCase(Locale.ROOT).replace(' ', '_');
        String mapped = fieldDictionaryRepository.findByDictionaryTypeAndDictionaryKey("APARTMENT_TYPE", key)
                .filter(dictionary -> dictionary.isEnabled())
                .map(dictionary -> dictionary.getDictionaryValue())
                .orElse(normalized);
        if (mapped.equals(normalized)) {
            return new NormalizationResult(mapped, "ORIGINAL");
        }
        return new NormalizationResult(mapped, "NORMALIZED");
    }

    private void saveCleaningAudit(IntegrationJobEntity job,
                                   String fieldName,
                                   String rawValue,
                                   String normalizedValue,
                                   String sourceStatus,
                                   String defaultRuleCode) {
        CleaningAuditLogEntity logEntity = new CleaningAuditLogEntity();
        logEntity.setIntegrationJob(job);
        logEntity.setFieldName(fieldName);
        logEntity.setRawValue(rawValue);
        logEntity.setNormalizedValue(normalizedValue);
        logEntity.setSourceStatus(sourceStatus);
        logEntity.setRuleCode(ruleCodeFor(fieldName, defaultRuleCode));
        logEntity.setCreatedAt(OffsetDateTime.now());
        cleaningAuditLogRepository.save(logEntity);
    }

    private String ruleCodeFor(String fieldName) {
        return ruleCodeFor(fieldName, fieldName.toUpperCase(Locale.ROOT) + "_RULE");
    }

    private String ruleCodeFor(String fieldName, String fallback) {
        return cleaningRuleRepository.findFirstByFieldNameAndEnabledTrue(fieldName)
                .or(() -> cleaningRuleRepository.findFirstByFieldNameAndEnabledTrue(legacyFieldName(fieldName)))
                .map(rule -> rule.getRuleCode())
                .orElse(fallback);
    }

    private String legacyFieldName(String fieldName) {
        return switch (fieldName) {
            case "area" -> "area_m2";
            case "price" -> "price_yuan_month";
            default -> fieldName;
        };
    }

    private void markJobFailed(IntegrationJobEntity job, String message) {
        job.setStatus("FAILED");
        job.setErrorMessage(message);
        job.setUpdatedAt(OffsetDateTime.now());
        integrationJobRepository.save(job);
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

    private record NormalizationResult(String normalizedValue, String sourceStatus) {
    }

    private record CleaningSummary(int normalizedFieldCount,
                                   int nullFilledFieldCount,
                                   int invalidFieldCount,
                                   boolean abnormalCleaningDetected) {
    }
}
