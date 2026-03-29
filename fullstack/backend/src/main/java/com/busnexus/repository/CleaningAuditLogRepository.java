package com.busnexus.repository;

import com.busnexus.entity.CleaningAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CleaningAuditLogRepository extends JpaRepository<CleaningAuditLogEntity, Long> {
}
