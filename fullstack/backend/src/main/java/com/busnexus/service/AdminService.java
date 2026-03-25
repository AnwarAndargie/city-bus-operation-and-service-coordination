package com.busnexus.service;

import com.busnexus.auth.AuthzService;
import com.busnexus.common.AppException;
import com.busnexus.common.ErrorCode;
import com.busnexus.dto.admin.DictionaryRequest;
import com.busnexus.dto.admin.SortingWeightsRequest;
import com.busnexus.dto.admin.TemplateRequest;
import com.busnexus.entity.FieldDictionaryEntity;
import com.busnexus.entity.MessageTemplateEntity;
import com.busnexus.entity.SortingRuleWeightEntity;
import com.busnexus.repository.FieldDictionaryRepository;
import com.busnexus.repository.MessageTemplateRepository;
import com.busnexus.repository.SortingRuleWeightRepository;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AdminService {

    private final AuthzService authzService;
    private final MessageTemplateRepository messageTemplateRepository;
    private final SortingRuleWeightRepository sortingRuleWeightRepository;
    private final FieldDictionaryRepository fieldDictionaryRepository;
    private final TaskWorkflowService taskWorkflowService;

    public AdminService(AuthzService authzService,
                        MessageTemplateRepository messageTemplateRepository,
                        SortingRuleWeightRepository sortingRuleWeightRepository,
                        FieldDictionaryRepository fieldDictionaryRepository,
                        TaskWorkflowService taskWorkflowService) {
        this.authzService = authzService;
        this.messageTemplateRepository = messageTemplateRepository;
        this.sortingRuleWeightRepository = sortingRuleWeightRepository;
        this.fieldDictionaryRepository = fieldDictionaryRepository;
        this.taskWorkflowService = taskWorkflowService;
    }

    public List<MessageTemplateEntity> templates() {
        authzService.requireRole("ADMIN");
        return messageTemplateRepository.findAll();
    }

    @Transactional
    public MessageTemplateEntity createTemplate(TemplateRequest request) {
        Long adminId = authzService.requireRole("ADMIN").id();
        MessageTemplateEntity entity = new MessageTemplateEntity();
        entity.setCode(request.code());
        entity.setTitle(request.title());
        entity.setBody(request.body());
        entity.setSensitivityLevel(request.sensitivityLevel());
        entity.setEnabled(request.enabled());
        MessageTemplateEntity saved = messageTemplateRepository.save(entity);
        createApprovalTask(adminId, "template create", Map.of("templateId", saved.getId(), "code", saved.getCode(), "action", "CREATE"));
        return saved;
    }

    @Transactional
    public MessageTemplateEntity updateTemplate(Long id, TemplateRequest request) {
        Long adminId = authzService.requireRole("ADMIN").id();
        MessageTemplateEntity entity = messageTemplateRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Template not found"));
        entity.setTitle(request.title());
        entity.setBody(request.body());
        entity.setSensitivityLevel(request.sensitivityLevel());
        entity.setEnabled(request.enabled());
        MessageTemplateEntity saved = messageTemplateRepository.save(entity);
        createApprovalTask(adminId, "template update", Map.of("templateId", saved.getId(), "code", saved.getCode(), "action", "UPDATE"));
        return saved;
    }

    @Transactional
    public void deleteTemplate(Long id) {
        Long adminId = authzService.requireRole("ADMIN").id();
        MessageTemplateEntity entity = messageTemplateRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Template not found"));
        createApprovalTask(adminId, "template delete", Map.of("templateId", entity.getId(), "code", entity.getCode(), "action", "DELETE"));
        messageTemplateRepository.deleteById(id);
    }

    public List<SortingRuleWeightEntity> sortingWeights() {
        authzService.requireRole("ADMIN");
        return sortingRuleWeightRepository.findByActiveTrueOrderByIdDesc();
    }

    @Transactional
    public SortingRuleWeightEntity updateSortingWeights(SortingWeightsRequest request) {
        Long adminId = authzService.requireRole("ADMIN").id();
        sortingRuleWeightRepository.findByActiveTrueOrderByIdDesc().forEach(weight -> {
            weight.setActive(false);
            sortingRuleWeightRepository.save(weight);
        });
        SortingRuleWeightEntity entity = new SortingRuleWeightEntity();
        entity.setFrequencyPriorityWeight(request.frequencyPriorityWeight());
        entity.setStopPopularityWeight(request.stopPopularityWeight());
        entity.setVersionComment(request.versionComment());
        entity.setActive(true);
        SortingRuleWeightEntity saved = sortingRuleWeightRepository.save(entity);
        createApprovalTask(adminId, "sorting weights update", Map.of(
                "sortingWeightId", saved.getId(),
                "frequencyPriorityWeight", saved.getFrequencyPriorityWeight(),
                "stopPopularityWeight", saved.getStopPopularityWeight(),
                "action", "UPDATE"
        ));
        return saved;
    }

    public List<FieldDictionaryEntity> dictionaries() {
        authzService.requireRole("ADMIN");
        return fieldDictionaryRepository.findAll();
    }

    @Transactional
    public FieldDictionaryEntity createDictionary(DictionaryRequest request) {
        Long adminId = authzService.requireRole("ADMIN").id();
        FieldDictionaryEntity entity = new FieldDictionaryEntity();
        entity.setDictionaryType(request.dictionaryType());
        entity.setDictionaryKey(request.dictionaryKey());
        entity.setDictionaryValue(request.dictionaryValue());
        entity.setEnabled(request.enabled());
        FieldDictionaryEntity saved = fieldDictionaryRepository.save(entity);
        createApprovalTask(adminId, "dictionary create", Map.of("dictionaryId", saved.getId(), "action", "CREATE"));
        return saved;
    }

    @Transactional
    public FieldDictionaryEntity updateDictionary(Long id, DictionaryRequest request) {
        Long adminId = authzService.requireRole("ADMIN").id();
        FieldDictionaryEntity entity = fieldDictionaryRepository.findById(id)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Dictionary not found"));
        entity.setDictionaryValue(request.dictionaryValue());
        entity.setEnabled(request.enabled());
        FieldDictionaryEntity saved = fieldDictionaryRepository.save(entity);
        createApprovalTask(adminId, "dictionary update", Map.of("dictionaryId", saved.getId(), "action", "UPDATE"));
        return saved;
    }

    @Transactional
    public void deleteDictionary(Long id) {
        Long adminId = authzService.requireRole("ADMIN").id();
        createApprovalTask(adminId, "dictionary delete", Map.of("dictionaryId", id, "action", "DELETE"));
        fieldDictionaryRepository.deleteById(id);
    }

    private void createApprovalTask(Long adminId, String changeType, Map<String, Object> payload) {
        Map<String, Object> taskPayload = new HashMap<>(payload);
        taskPayload.put("changeType", changeType);
        taskWorkflowService.createSystemTask(
                "ADMIN_CONFIGURATION_CHANGE",
                "Admin " + changeType + " awaiting dispatcher approval",
                taskPayload,
                adminId,
                MDC.get("traceId")
        );
    }
}
