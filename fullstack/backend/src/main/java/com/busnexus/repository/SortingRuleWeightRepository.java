package com.busnexus.repository;

import com.busnexus.entity.SortingRuleWeightEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SortingRuleWeightRepository extends JpaRepository<SortingRuleWeightEntity, Long> {
    List<SortingRuleWeightEntity> findByActiveTrueOrderByIdDesc();
}
