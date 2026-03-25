package com.busnexus.repository;

import com.busnexus.entity.WorkflowInstanceEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkflowInstanceRepository extends JpaRepository<WorkflowInstanceEntity, Long> {
    List<WorkflowInstanceEntity> findByTask_Id(Long taskId);

    Optional<WorkflowInstanceEntity> findFirstByTask_IdOrderByIdDesc(Long taskId);
}
