package com.kibo.dropservice.dto;

import com.kibo.dropservice.entity.Drop;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

public class DropResponse implements Serializable {
    private Long id;
    private String name;
    private int totalUnits;
    private int availableUnits;
    private BigDecimal unitPrice;
    private Instant startsAt;

    public static DropResponse from(Drop drop) {
        DropResponse r = new DropResponse();
        r.id = drop.getId();
        r.name = drop.getName();
        r.totalUnits = drop.getTotalUnits();
        r.availableUnits = drop.getAvailableUnits();
        r.unitPrice = drop.getUnitPrice();
        r.startsAt = drop.getStartsAt();
        return r;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public int getTotalUnits() { return totalUnits; }
    public int getAvailableUnits() { return availableUnits; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public Instant getStartsAt() { return startsAt; }
}
