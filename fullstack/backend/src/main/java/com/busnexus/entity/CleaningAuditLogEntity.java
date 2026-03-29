package com.busnexus.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "cleaning_audit_logs", schema = "busnexus")
public class CleaningAuditLogEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "integration_job_id", nullable = false)
    private IntegrationJobEntity integrationJob;

    @Column(name = "field_name", nullable = false)
    private String fieldName;

    @Column(name = "raw_value")
    private String rawValue;

    @Column(name = "normalized_value")
    private String normalizedValue;

    @Column(name = "source_status", nullable = false)
    private String sourceStatus;

    @Column(name = "rule_code")
    private String ruleCode;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    public void setIntegrationJob(IntegrationJobEntity integrationJob) { this.integrationJob = integrationJob; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }
    public void setRawValue(String rawValue) { this.rawValue = rawValue; }
    public void setNormalizedValue(String normalizedValue) { this.normalizedValue = normalizedValue; }
    public void setSourceStatus(String sourceStatus) { this.sourceStatus = sourceStatus; }
    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
