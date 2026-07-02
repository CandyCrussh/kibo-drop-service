package com.kibo.dropservice.messaging.events;

import java.io.Serializable;
import java.time.Instant;

/**
 * Generic envelope published for every hold lifecycle transition.
 * eventType is one of: HOLD_CREATED, HOLD_CONFIRMED, HOLD_CANCELLED, HOLD_EXPIRED
 */
public class HoldEvent implements Serializable {
    private String eventType;
    private Long holdId;
    private Long dropId;
    private String customerId;
    private int quantity;
    private Instant occurredAt;

    public HoldEvent() {
    }

    public HoldEvent(String eventType, Long holdId, Long dropId, String customerId, int quantity, Instant occurredAt) {
        this.eventType = eventType;
        this.holdId = holdId;
        this.dropId = dropId;
        this.customerId = customerId;
        this.quantity = quantity;
        this.occurredAt = occurredAt;
    }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public Long getHoldId() { return holdId; }
    public void setHoldId(Long holdId) { this.holdId = holdId; }
    public Long getDropId() { return dropId; }
    public void setDropId(Long dropId) { this.dropId = dropId; }
    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }
}
