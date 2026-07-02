package com.kibo.dropservice.service;

import com.kibo.dropservice.dto.CreateHoldRequest;
import com.kibo.dropservice.entity.Drop;
import com.kibo.dropservice.entity.Hold;
import com.kibo.dropservice.entity.HoldStatus;
import com.kibo.dropservice.exception.InsufficientUnitsException;
import com.kibo.dropservice.exception.InvalidHoldStateException;
import com.kibo.dropservice.messaging.HoldEventPublisher;
import com.kibo.dropservice.repository.DropRepository;
import com.kibo.dropservice.repository.HoldRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * These tests run entirely against mocked repositories/publisher - no live
 * MySQL/Redis/Kafka required, per the assignment's constraint. The
 * concurrency guarantee itself lives in DropRepository's conditional UPDATE
 * (verified by a real integration/load test would be the natural next step -
 * see README "what I'd build next"). Here we verify the service correctly
 * *reacts* to what that atomic operation reports back (0 vs 1 rows affected),
 * which is the behavior that actually determines correctness under a race.
 */
@ExtendWith(MockitoExtension.class)
class HoldServiceTest {

    @Mock private DropRepository dropRepository;
    @Mock private HoldRepository holdRepository;
    @Mock private HoldEventPublisher eventPublisher;

    private HoldService holdService;

    @BeforeEach
    void setUp() {
        holdService = new HoldService(dropRepository, holdRepository, eventPublisher);
    }

    private Drop drop(Long id, int availableUnits) {
        Drop d = new Drop("Test Drop", 5, new BigDecimal("10.00"), Instant.now(), 120);
        setId(d, id);
        return d;
    }

    private void setId(Object entity, Long id) {
        try {
            Field f = entity.getClass().getDeclaredField("id");
            f.setAccessible(true);
            f.set(entity, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void createHold_succeedsWhenUnitsAvailable() {
        Long dropId = 1L;
        when(dropRepository.findById(dropId)).thenReturn(Optional.of(drop(dropId, 5)));
        when(dropRepository.decrementAvailableUnits(dropId, 2)).thenReturn(1); // atomic UPDATE affected 1 row
        when(holdRepository.save(any(Hold.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateHoldRequest req = new CreateHoldRequest();
        req.setCustomerId("cust-1");
        req.setQuantity(2);

        Hold hold = holdService.createHold(dropId, req);

        assertEquals(HoldStatus.ACTIVE, hold.getStatus());
        assertEquals(2, hold.getQuantity());
        verify(eventPublisher).publish(eq("HOLD_CREATED"), any(Hold.class));
    }

    /**
     * The critical race scenario: two holds request the last unit(s) at once.
     * The atomic conditional UPDATE (mocked here) is what MySQL guarantees
     * only lets one succeed - we assert the service correctly turns a
     * "0 rows updated" result into a rejection rather than a false success.
     */
    @Test
    void createHold_rejectsWhenAtomicDecrementFindsInsufficientUnits() {
        Long dropId = 1L;
        when(dropRepository.findById(dropId)).thenReturn(Optional.of(drop(dropId, 1)));
        // Simulates: another concurrent request already consumed the last unit
        when(dropRepository.decrementAvailableUnits(dropId, 1)).thenReturn(0);

        CreateHoldRequest req = new CreateHoldRequest();
        req.setCustomerId("cust-2");
        req.setQuantity(1);

        assertThrows(InsufficientUnitsException.class, () -> holdService.createHold(dropId, req));
        verify(holdRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void createHold_isIdempotent_returnsExistingHoldForSameKey() {
        Long dropId = 1L;
        Hold existing = new Hold(dropId, "cust-3", 1, Instant.now(), Instant.now().plusSeconds(60), "key-123");
        when(holdRepository.findByIdempotencyKey("key-123")).thenReturn(Optional.of(existing));

        CreateHoldRequest req = new CreateHoldRequest();
        req.setCustomerId("cust-3");
        req.setQuantity(1);
        req.setIdempotencyKey("key-123");

        Hold result = holdService.createHold(dropId, req);

        assertSame(existing, result);
        verify(dropRepository, never()).decrementAvailableUnits(any(), anyInt());
    }

    @Test
    void confirmHold_succeedsForActiveNonExpiredHold() {
        Long holdId = 10L;
        Hold hold = new Hold(1L, "cust-1", 1, Instant.now(), Instant.now().plusSeconds(60), null);
        setId(hold, holdId);
        when(holdRepository.findById(holdId)).thenReturn(Optional.of(hold));
        when(holdRepository.save(any(Hold.class))).thenAnswer(inv -> inv.getArgument(0));

        Hold result = holdService.confirmHold(holdId);

        assertEquals(HoldStatus.CONFIRMED, result.getStatus());
        verify(eventPublisher).publish(eq("HOLD_CONFIRMED"), any(Hold.class));
    }

    @Test
    void confirmHold_rejectsAlreadyConfirmedHold_doubleConfirm() {
        Long holdId = 11L;
        Hold hold = new Hold(1L, "cust-1", 1, Instant.now(), Instant.now().plusSeconds(60), null);
        setId(hold, holdId);
        hold.setStatus(HoldStatus.CONFIRMED);
        when(holdRepository.findById(holdId)).thenReturn(Optional.of(hold));

        assertThrows(InvalidHoldStateException.class, () -> holdService.confirmHold(holdId));
        verify(holdRepository, never()).save(any());
    }

    @Test
    void confirmHold_rejectsExpiredHold_andSettlesItAsExpired() {
        Long holdId = 12L;
        Hold hold = new Hold(1L, "cust-1", 2, Instant.now().minusSeconds(200), Instant.now().minusSeconds(80), null);
        setId(hold, holdId);
        when(holdRepository.findById(holdId)).thenReturn(Optional.of(hold));
        when(holdRepository.save(any(Hold.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(InvalidHoldStateException.class, () -> holdService.confirmHold(holdId));

        // Lazily settled: units should be released back to the pool
        verify(dropRepository).incrementAvailableUnits(1L, 2);
        ArgumentCaptor<Hold> captor = ArgumentCaptor.forClass(Hold.class);
        verify(holdRepository).save(captor.capture());
        assertEquals(HoldStatus.EXPIRED, captor.getValue().getStatus());
    }

    @Test
    void cancelHold_thenConfirm_isRejected() {
        Long holdId = 13L;
        Hold hold = new Hold(1L, "cust-1", 1, Instant.now(), Instant.now().plusSeconds(60), null);
        setId(hold, holdId);
        hold.setStatus(HoldStatus.CANCELLED);
        when(holdRepository.findById(holdId)).thenReturn(Optional.of(hold));

        assertThrows(InvalidHoldStateException.class, () -> holdService.confirmHold(holdId));
    }

    @Test
    void cancelHold_releasesUnitsBackToPool() {
        Long holdId = 14L;
        Hold hold = new Hold(1L, "cust-1", 3, Instant.now(), Instant.now().plusSeconds(60), null);
        setId(hold, holdId);
        when(holdRepository.findById(holdId)).thenReturn(Optional.of(hold));
        when(holdRepository.save(any(Hold.class))).thenAnswer(inv -> inv.getArgument(0));

        Hold result = holdService.cancelHold(holdId);

        assertEquals(HoldStatus.CANCELLED, result.getStatus());
        verify(dropRepository).incrementAvailableUnits(1L, 3);
        verify(eventPublisher).publish(eq("HOLD_CANCELLED"), any(Hold.class));
    }

    @Test
    void expireHold_isNoOpIfAlreadySettled() {
        // Guards against a race between the sweep job and a concurrent confirm/cancel
        Hold hold = new Hold(1L, "cust-1", 1, Instant.now(), Instant.now().minusSeconds(1), null);
        hold.setStatus(HoldStatus.CONFIRMED);

        holdService.expireHold(hold);

        verify(holdRepository, never()).save(any());
        verify(dropRepository, never()).incrementAvailableUnits(any(), anyInt());
        verifyNoInteractions(eventPublisher);
    }
}
