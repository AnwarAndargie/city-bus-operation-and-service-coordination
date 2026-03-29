package com.busnexus.repository;

import com.busnexus.entity.CleaningRuleEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CleaningRuleRepository extends JpaRepository<CleaningRuleEntity, Long> {
    Optional<CleaningRuleEntity> findByRuleCode(String ruleCode);

    Optional<CleaningRuleEntity> findFirstByFieldNameAndEnabledTrue(String fieldName);
}
