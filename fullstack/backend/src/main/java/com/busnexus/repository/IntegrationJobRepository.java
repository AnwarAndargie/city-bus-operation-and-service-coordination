package com.busnexus.repository;

import com.busnexus.entity.IntegrationJobEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntegrationJobRepository extends JpaRepository<IntegrationJobEntity, Long> {
    Page<IntegrationJobEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
