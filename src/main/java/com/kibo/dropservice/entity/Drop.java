package com.kibo.dropservice.entity;

import jakarta.persistence.*;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "drops")
public class Drop implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(name = "total_units", nullable = false)
    private int totalUnits;

    // Source of truth for remaining inventory. All mutations go through
    // an atomic conditional UPDATE in the repository layer - never a
    // read-modify-write via this setter in a transaction that isn't guarded.
    @Column(name = "available_units", nullable = false)
    private int availableUnits;

    @Column(name = "unit_price", precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "hold_ttl_seconds", nullable = false)
    private int holdTtlSeconds = 120;

    protected Drop() {
    }

    public Drop(String name, int totalUnits, BigDecimal unitPrice, Instant startsAt, int holdTtlSeconds) {
        this.name = name;
        this.totalUnits = totalUnits;
        this.availableUnits = totalUnits;
        this.unitPrice = unitPrice;
        this.startsAt = startsAt;
        this.holdTtlSeconds = holdTtlSeconds;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public int getTotalUnits() { return totalUnits; }
    public int getAvailableUnits() { return availableUnits; }
    public void setAvailableUnits(int availableUnits) { this.availableUnits = availableUnits; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public Instant getStartsAt() { return startsAt; }
    public int getHoldTtlSeconds() { return holdTtlSeconds; }
}
