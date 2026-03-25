package com.busnexus.repository;

import com.busnexus.entity.MessageEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MessageRepository extends JpaRepository<MessageEntity, Long> {
    Page<MessageEntity> findByUser_Id(Long userId, Pageable pageable);

    Page<MessageEntity> findByUser_IdAndStatus(Long userId, String status, Pageable pageable);

    Optional<MessageEntity> findFirstByUser_IdAndEventTypeOrderByCreatedAtDesc(Long userId, String eventType);
}
