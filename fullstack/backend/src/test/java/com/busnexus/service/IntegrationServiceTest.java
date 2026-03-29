package com.busnexus.service;

import com.busnexus.auth.AuthzService;
import com.busnexus.auth.CurrentUser;
import com.busnexus.dto.integration.IntegrationImportRequest;
import com.busnexus.entity.CleaningAuditLogEntity;
import com.busnexus.entity.CleaningRuleEntity;
import com.busnexus.entity.FieldMappingVersionEntity;
import com.busnexus.entity.IntegrationJobEntity;
import com.busnexus.entity.TaskEntity;
import com.busnexus.entity.UserEntity;
import com.busnexus.mq.EventPublisher;
import com.busnexus.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationServiceTest {

    @Mock private AuthzService authzService;
    @Mock private IntegrationJobRepository integrationJobRepository;
    @Mock private UserRepository userRepository;
    @Mock private EventPublisher eventPublisher;
    @Mock private TaskWorkflowService taskWorkflowService;
    @Mock private FieldDictionaryRepository fieldDictionaryRepository;
    @Mock private CleaningRuleRepository cleaningRuleRepository;
    @Mock private FieldMappingVersionRepository fieldMappingVersionRepository;
    @Mock private CleaningAuditLogRepository cleaningAuditLogRepository;

    private IntegrationService integrationService;

    @BeforeEach
    void setUp() {
        integrationService = new IntegrationService(
                authzService,
                integrationJobRepository,
                userRepository,
                eventPublisher,
                taskWorkflowService,
                new ObjectMapper(),
                new DataStandardizationService(),
                fieldDictionaryRepository,
                cleaningRuleRepository,
                fieldMappingVersionRepository,
                cleaningAuditLogRepository
        );
    }

    @Test
    void importDataShouldParseJsonAndCreateMappingVersion() {
        when(authzService.requireRole("ADMIN")).thenReturn(new CurrentUser(1L, "admin01", Set.of("ADMIN"), "t"));
        UserEntity user = new UserEntity();
        user.setUsername("admin01");
        user.setEnabled(true);
        user.setPasswordHash("x");
        user.setCreatedAt(OffsetDateTime.now());
        user.setUpdatedAt(OffsetDateTime.now());
        setId(user, UserEntity.class, 1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(integrationJobRepository.save(any(IntegrationJobEntity.class))).thenAnswer(invocation -> {
            IntegrationJobEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                setId(entity, IntegrationJobEntity.class, 77L);
            }
            return entity;
        });
        when(fieldMappingVersionRepository.findTopBySourceTypeOrderByVersionNoDesc("JSON")).thenReturn(Optional.empty());
        when(fieldMappingVersionRepository.save(any(FieldMappingVersionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(taskWorkflowService.createSystemTask(any(), any(), any(), any(), any())).thenAnswer(invocation -> {
            TaskEntity task = new TaskEntity();
            setId(task, TaskEntity.class, 500L);
            return task;
        });

        var response = integrationService.importData(new IntegrationImportRequest(
                "JSON",
                "{\"records\":[{\"routeNumber\":\"10\",\"routeName\":\"Circle\",\"stopName\":\"Center\",\"area\":\"40 sqm\",\"price\":\"100 yuan/month\"}]}"
        ));

        assertEquals("SUCCESS", response.status());
        assertEquals(true, response.abnormalCleaningDetected());
        verify(fieldMappingVersionRepository).save(any(FieldMappingVersionEntity.class));
        verify(cleaningAuditLogRepository, atLeastOnce()).save(any());
    }

    @Test
    void importDataShouldAuditResidentialAreaNameCleaning() {
        when(authzService.requireRole("ADMIN")).thenReturn(new CurrentUser(1L, "admin01", Set.of("ADMIN"), "t"));
        UserEntity user = new UserEntity();
        user.setUsername("admin01");
        user.setEnabled(true);
        user.setPasswordHash("x");
        user.setCreatedAt(OffsetDateTime.now());
        user.setUpdatedAt(OffsetDateTime.now());
        setId(user, UserEntity.class, 1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(integrationJobRepository.save(any(IntegrationJobEntity.class))).thenAnswer(invocation -> {
            IntegrationJobEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                setId(entity, IntegrationJobEntity.class, 88L);
            }
            return entity;
        });
        when(fieldMappingVersionRepository.findTopBySourceTypeOrderByVersionNoDesc("JSON")).thenReturn(Optional.empty());
        when(fieldMappingVersionRepository.save(any(FieldMappingVersionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(taskWorkflowService.createSystemTask(any(), any(), any(), any(), any())).thenAnswer(invocation -> {
            TaskEntity task = new TaskEntity();
            setId(task, TaskEntity.class, 900L);
            return task;
        });

        integrationService.importData(new IntegrationImportRequest(
                "JSON",
                "{\"records\":[{\"routeNumber\":\"10\",\"routeName\":\"Circle\",\"stopName\":\"Center\",\"address\":\"Main Rd\",\"residential_area_name\":\"   \"}]}"
        ));

        ArgumentCaptor<CleaningAuditLogEntity> captor = ArgumentCaptor.forClass(CleaningAuditLogEntity.class);
        verify(cleaningAuditLogRepository, atLeastOnce()).save(captor.capture());
        List<CleaningAuditLogEntity> logs = captor.getAllValues();

        assertTrue(logs.stream().anyMatch(log -> "residentialAreaName".equals(readField(log, "fieldName"))));
        assertTrue(logs.stream().anyMatch(log -> "residentialAreaName".equals(readField(log, "fieldName"))
                && "NULL_FILLED".equals(readField(log, "sourceStatus"))));
    }

    @Test
    void importDataShouldApplyConfiguredRuleCodesForAreaAndPrice() {
        when(authzService.requireRole("ADMIN")).thenReturn(new CurrentUser(1L, "admin01", Set.of("ADMIN"), "t"));
        UserEntity user = new UserEntity();
        user.setUsername("admin01");
        user.setEnabled(true);
        user.setPasswordHash("x");
        user.setCreatedAt(OffsetDateTime.now());
        user.setUpdatedAt(OffsetDateTime.now());
        setId(user, UserEntity.class, 1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(integrationJobRepository.save(any(IntegrationJobEntity.class))).thenAnswer(invocation -> {
            IntegrationJobEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                setId(entity, IntegrationJobEntity.class, 99L);
            }
            return entity;
        });
        when(fieldMappingVersionRepository.findTopBySourceTypeOrderByVersionNoDesc("JSON")).thenReturn(Optional.empty());
        when(fieldMappingVersionRepository.save(any(FieldMappingVersionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(taskWorkflowService.createSystemTask(any(), any(), any(), any(), any())).thenAnswer(invocation -> {
            TaskEntity task = new TaskEntity();
            setId(task, TaskEntity.class, 901L);
            return task;
        });

        CleaningRuleEntity areaRule = mock(CleaningRuleEntity.class);
        when(areaRule.getRuleCode()).thenReturn("AREA_UNIT_STANDARD");
        CleaningRuleEntity priceRule = mock(CleaningRuleEntity.class);
        when(priceRule.getRuleCode()).thenReturn("PRICE_UNIT_STANDARD");
        when(cleaningRuleRepository.findFirstByFieldNameAndEnabledTrue(any())).thenAnswer(invocation -> {
            String field = invocation.getArgument(0, String.class);
            if ("area_m2".equals(field)) {
                return Optional.of(areaRule);
            }
            if ("price_yuan_month".equals(field)) {
                return Optional.of(priceRule);
            }
            return Optional.empty();
        });

        integrationService.importData(new IntegrationImportRequest(
                "JSON",
                "{\"records\":[{\"routeNumber\":\"10\",\"routeName\":\"Circle\",\"stopName\":\"Center\",\"area\":\"40 sqm\",\"price\":\"100 yuan/month\"}]}"
        ));

        ArgumentCaptor<CleaningAuditLogEntity> captor = ArgumentCaptor.forClass(CleaningAuditLogEntity.class);
        verify(cleaningAuditLogRepository, atLeastOnce()).save(captor.capture());
        List<CleaningAuditLogEntity> logs = captor.getAllValues();

        assertTrue(logs.stream().anyMatch(log -> "area".equals(readField(log, "fieldName"))
                && "AREA_UNIT_STANDARD".equals(readField(log, "ruleCode"))));
        assertTrue(logs.stream().anyMatch(log -> "price".equals(readField(log, "fieldName"))
                && "PRICE_UNIT_STANDARD".equals(readField(log, "ruleCode"))));
    }

    private void setId(Object target, Class<?> type, Long value) {
        try {
            var field = type.getDeclaredField("id");
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }
    }

    private Object readField(Object target, String fieldName) {
        try {
            var field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }
    }
}
