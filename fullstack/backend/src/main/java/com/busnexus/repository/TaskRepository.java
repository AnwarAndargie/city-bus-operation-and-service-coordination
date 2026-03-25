package com.busnexus.repository;

import com.busnexus.entity.TaskEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.List;

public interface TaskRepository extends JpaRepository<TaskEntity, Long> {
    Page<TaskEntity> findByCategoryContainingIgnoreCaseAndStatusContainingIgnoreCase(String category, String status, Pageable pageable);

    List<TaskEntity> findByStatusInAndDeadlineAtBeforeAndEscalationAlertSentFalse(List<String> statuses, OffsetDateTime deadlineAt);
}
