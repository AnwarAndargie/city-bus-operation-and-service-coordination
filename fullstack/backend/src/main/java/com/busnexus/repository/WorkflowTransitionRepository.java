package com.busnexus.repository;

import com.busnexus.entity.WorkflowTransitionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WorkflowTransitionRepository extends JpaRepository<WorkflowTransitionEntity, Long> {
    List<WorkflowTransitionEntity> findByWorkflowInstance_IdOrderByCreatedAtAsc(Long workflowInstanceId);
}
