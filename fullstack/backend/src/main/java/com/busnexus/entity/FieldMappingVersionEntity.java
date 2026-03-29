package com.busnexus.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;

@Entity
@Table(name = "field_mapping_versions", schema = "busnexus")
public class FieldMappingVersionEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "integration_job_id", nullable = false)
    private IntegrationJobEntity integrationJob;

    @Column(name = "source_type", nullable = false)
    private String sourceType;

    @Column(name = "version_no", nullable = false)
    private int versionNo;

    @Column(name = "mapping_json", nullable = false)
    @JdbcTypeCode(SqlTypes.JSON)
    private String mappingJson;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    public Long getId() { return id; }
    public IntegrationJobEntity getIntegrationJob() { return integrationJob; }
    public void setIntegrationJob(IntegrationJobEntity integrationJob) { this.integrationJob = integrationJob; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public int getVersionNo() { return versionNo; }
    public void setVersionNo(int versionNo) { this.versionNo = versionNo; }
    public String getMappingJson() { return mappingJson; }
    public void setMappingJson(String mappingJson) { this.mappingJson = mappingJson; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
