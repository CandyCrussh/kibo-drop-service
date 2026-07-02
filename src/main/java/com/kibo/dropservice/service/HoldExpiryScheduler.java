package com.kibo.dropservice.service;

import com.kibo.dropservice.entity.Hold;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Polling sweep for expired holds. Simple and reliable for the scope of this
 * assignment. The scale-up alternative (documented in README) is scheduling
 * a delayed "check expiry" signal (e.g. via a Kafka delay-topic / scheduled
 * producer pattern) when a hold is created instead of polling - avoids the
 * fixed-interval latency and the periodic full scan, at the cost of extra
 * infrastructure for the delayed-delivery mechanism.
 */
@Component
public class HoldExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(HoldExpiryScheduler.class);

    private final HoldService holdService;

    public HoldExpiryScheduler(HoldService holdService) {
        this.holdService = holdService;
    }

    @Scheduled(fixedDelayString = "${drop.expiry-sweep.interval-ms:5000}")
    public void sweepExpiredHolds() {
        List<Hold> expired = holdService.findExpiredActiveHolds(Instant.now());
        for (Hold hold : expired) {
            try {
                holdService.expireHold(hold);
            } catch (Exception e) {
                log.error("Failed to expire hold {}: {}", hold.getId(), e.getMessage());
            }
        }
        if (!expired.isEmpty()) {
            log.info("Expired {} stale hold(s)", expired.size());
        }
    }
}
