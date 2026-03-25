package com.busnexus.repository;

import com.busnexus.entity.ReservationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.List;

public interface ReservationRepository extends JpaRepository<ReservationEntity, Long> {
    Page<ReservationEntity> findByUser_IdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    List<ReservationEntity> findByStatusAndScheduledStartTimeBefore(String status, OffsetDateTime scheduledStartTime);

    List<ReservationEntity> findByStatusAndReminderQueuedAtIsNullAndScheduledStartTimeBefore(String status, OffsetDateTime scheduledStartTime);
}
