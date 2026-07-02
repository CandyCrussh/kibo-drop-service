package com.kibo.dropservice.service;

import com.kibo.dropservice.dto.CreateHoldRequest;
import com.kibo.dropservice.entity.Drop;
import com.kibo.dropservice.entity.Hold;
import com.kibo.dropservice.entity.HoldStatus;
import com.kibo.dropservice.exception.DropNotFoundException;
import com.kibo.dropservice.exception.HoldNotFoundException;
import com.kibo.dropservice.exception.InsufficientUnitsException;
import com.kibo.dropservice.exception.InvalidHoldStateException;
import com.kibo.dropservice.messaging.HoldEventPublisher;
import com.kibo.dropservice.repository.DropRepository;
import com.kibo.dropservice.repository.HoldRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class HoldService {

    private final DropRepository dropRepository;
    private final HoldRepository holdRepository;
    private final HoldEventPublisher eventPublisher;

    public HoldService(DropRepository dropRepository, HoldRepository holdRepository, HoldEventPublisher eventPublisher) {
        this.dropRepository = dropRepository;
        this.holdRepository = holdRepository;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Places a hold on {quantity} units of a drop.
     *
     * Concurrency: the actual "never oversell" guarantee comes entirely from
     * DropRepository#decrementAvailableUnits, a single conditional UPDATE
     * (available_units = available_units - :qty WHERE available_units >= :qty).
     * MySQL applies that WHERE-guarded write atomically per row, so when two
     * requests race for the last unit, only one UPDATE can affect a row - the
     * loser gets rowsAffected == 0 and is rejected with 409. No application-level
     * lock, no SELECT ... FOR UPDATE, no retry loop needed for correctness.
     */
    @Transactional
    public Hold createHold(Long dropId, CreateHoldRequest request) {
        if (request.getIdempotencyKey() != null) {
            var existing = holdRepository.findByIdempotencyKey(request.getIdempotencyKey());
            if (existing.isPresent()) {
                return existing.get();
            }
        }

        Drop drop = dropRepository.findById(dropId)
                .orElseThrow(() -> new DropNotFoundException("Drop " + dropId + " not found"));

        int rowsUpdated = dropRepository.decrementAvailableUnits(dropId, request.getQuantity());
        if (rowsUpdated == 0) {
            throw new InsufficientUnitsException(
                    "Not enough units available for drop " + dropId + " (requested " + request.getQuantity() + ")");
        }

        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(drop.getHoldTtlSeconds());
        Hold hold = new Hold(dropId, request.getCustomerId(), request.getQuantity(), now, expiresAt, request.getIdempotencyKey());
        hold = holdRepository.save(hold);

        eventPublisher.publish("HOLD_CREATED", hold);
        evictDropCache(dropId);
        return hold;
    }

    @Transactional
    public Hold confirmHold(Long holdId) {
        Hold hold = getHoldOrThrow(holdId);

        if (hold.getStatus() != HoldStatus.ACTIVE) {
            throw new InvalidHoldStateException("Hold " + holdId + " is " + hold.getStatus() + ", cannot confirm");
        }
        if (hold.getExpiresAt().isBefore(Instant.now())) {
            // Lazily settle the expiry now rather than waiting for the sweep job,
            // so the caller gets an accurate rejection instead of a false success.
            expireHold(hold);
            throw new InvalidHoldStateException("Hold " + holdId + " has expired");
        }

        hold.setStatus(HoldStatus.CONFIRMED);
        hold = holdRepository.save(hold);
        eventPublisher.publish("HOLD_CONFIRMED", hold);
        return hold;
    }

    @Transactional
    public Hold cancelHold(Long holdId) {
        Hold hold = getHoldOrThrow(holdId);

        if (hold.getStatus() != HoldStatus.ACTIVE) {
            throw new InvalidHoldStateException("Hold " + holdId + " is " + hold.getStatus() + ", cannot cancel");
        }

        hold.setStatus(HoldStatus.CANCELLED);
        hold = holdRepository.save(hold);
        dropRepository.incrementAvailableUnits(hold.getDropId(), hold.getQuantity());
        eventPublisher.publish("HOLD_CANCELLED", hold);
        evictDropCache(hold.getDropId());
        return hold;
    }

    /**
     * Invoked by the scheduled sweep for holds that were never confirmed in time.
     */
    @Transactional
    public void expireHold(Hold hold) {
        if (hold.getStatus() != HoldStatus.ACTIVE) {
            return; // already settled by a confirm/cancel that raced with the sweep
        }
        hold.setStatus(HoldStatus.EXPIRED);
        holdRepository.save(hold);
        dropRepository.incrementAvailableUnits(hold.getDropId(), hold.getQuantity());
        eventPublisher.publish("HOLD_EXPIRED", hold);
        evictDropCache(hold.getDropId());
    }

    public List<Hold> findExpiredActiveHolds(Instant now) {
        return holdRepository.findExpiredActiveHolds(HoldStatus.ACTIVE, now);
    }

    public Hold getHoldOrThrow(Long holdId) {
        return holdRepository.findById(holdId)
                .orElseThrow(() -> new HoldNotFoundException("Hold " + holdId + " not found"));
    }

    @CacheEvict(value = "drops", key = "#dropId")
    public void evictDropCache(Long dropId) {
        // body intentionally empty - eviction handled by @CacheEvict
    }
}
