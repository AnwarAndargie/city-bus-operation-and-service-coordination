package com.busnexus.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;

@Entity
@Table(name = "audit_logs", schema = "busnexus")
public class AuditLogEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "event_type", nullable = false)
    private String eventType;
    @Column(name = "entity_type", nullable = false)
    private String entityType;
    @Column(name = "entity_id", nullable = false)
    private String entityId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_user_id")
    private UserEntity actorUser;
    @Column(name = "trace_id")
    private String traceId;
    @Column(name = "details_json", nullable = false)
    @JdbcTypeCode(SqlTypes.JSON)
    private String detailsJson;
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    public void setEventType(String eventType) { this.eventType = eventType; }
    public void setEntityType(String entityType) { this.entityType = entityType; }
    public void setEntityId(String entityId) { this.entityId = entityId; }
    public void setActorUser(UserEntity actorUser) { this.actorUser = actorUser; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
    public void setDetailsJson(String detailsJson) { this.detailsJson = detailsJson; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
