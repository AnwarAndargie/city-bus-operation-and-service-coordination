package com.busnexus.repository;

import com.busnexus.entity.UserSessionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.OffsetDateTime;
import java.util.Optional;

public interface UserSessionRepository extends JpaRepository<UserSessionEntity, Long> {
    Optional<UserSessionEntity> findByTokenAndRevokedFalse(String token);

    @Query("select s from UserSessionEntity s join fetch s.user where s.token = :token and s.revoked = false")
    Optional<UserSessionEntity> findActiveSessionWithUserByToken(String token);

    void deleteByExpiresAtBefore(OffsetDateTime cutoff);
}
