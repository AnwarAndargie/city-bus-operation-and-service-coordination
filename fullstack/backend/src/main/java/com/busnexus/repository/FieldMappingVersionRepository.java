package com.busnexus.repository;

import com.busnexus.entity.FieldMappingVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FieldMappingVersionRepository extends JpaRepository<FieldMappingVersionEntity, Long> {
    Optional<FieldMappingVersionEntity> findTopBySourceTypeOrderByVersionNoDesc(String sourceType);
}
