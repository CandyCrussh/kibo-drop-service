package com.kibo.dropservice.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "holds")
public class Hold {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "drop_id", nullable = false)
    private Long dropId;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Column(nullable = false)
    private int quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HoldStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    // Idempotency key so a retried client request can't create two holds
    // for the same logical attempt.
    @Column(name = "idempotency_key", unique = true)
    private String idempotencyKey;

    protected Hold() {
    }

    public Hold(Long dropId, String customerId, int quantity, Instant createdAt, Instant expiresAt, String idempotencyKey) {
        this.dropId = dropId;
        this.customerId = customerId;
        this.quantity = quantity;
        this.status = HoldStatus.ACTIVE;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.idempotencyKey = idempotencyKey;
    }

    public Long getId() { return id; }
    public Long getDropId() { return dropId; }
    public String getCustomerId() { return customerId; }
    public int getQuantity() { return quantity; }
    public HoldStatus getStatus() { return status; }
    public void setStatus(HoldStatus status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public String getIdempotencyKey() { return idempotencyKey; }
}
