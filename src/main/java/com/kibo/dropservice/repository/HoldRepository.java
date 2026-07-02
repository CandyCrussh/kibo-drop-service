package com.kibo.dropservice.repository;

import com.kibo.dropservice.entity.Hold;
import com.kibo.dropservice.entity.HoldStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface HoldRepository extends JpaRepository<Hold, Long> {

    Optional<Hold> findByIdempotencyKey(String idempotencyKey);

    @Query("SELECT h FROM Hold h WHERE h.status = :status AND h.expiresAt <= :now")
    List<Hold> findExpiredActiveHolds(@Param("status") HoldStatus status, @Param("now") Instant now);
}
