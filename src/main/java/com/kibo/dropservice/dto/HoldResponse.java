package com.kibo.dropservice.dto;

import com.kibo.dropservice.entity.Hold;

import java.time.Instant;

public class HoldResponse {
    private Long id;
    private Long dropId;
    private String customerId;
    private int quantity;
    private String status;
    private Instant createdAt;
    private Instant expiresAt;

    public static HoldResponse from(Hold hold) {
        HoldResponse r = new HoldResponse();
        r.id = hold.getId();
        r.dropId = hold.getDropId();
        r.customerId = hold.getCustomerId();
        r.quantity = hold.getQuantity();
        r.status = hold.getStatus().name();
        r.createdAt = hold.getCreatedAt();
        r.expiresAt = hold.getExpiresAt();
        return r;
    }

    public Long getId() { return id; }
    public Long getDropId() { return dropId; }
    public String getCustomerId() { return customerId; }
    public int getQuantity() { return quantity; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
}
