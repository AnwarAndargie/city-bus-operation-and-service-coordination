package com.busnexus.repository;

import com.busnexus.entity.SystemAlertEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemAlertRepository extends JpaRepository<SystemAlertEntity, Long> {
    Page<SystemAlertEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    boolean existsByAlertTypeAndStatus(String alertType, String status);
}
