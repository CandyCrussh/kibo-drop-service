package com.kibo.dropservice.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public class CreateHoldRequest {

    @NotBlank(message = "customerId is required")
    private String customerId;

    @Min(value = 1, message = "quantity must be at least 1")
    private int quantity;

    // Optional: lets a client safely retry a request without risking a
    // double-hold if the first response was lost in transit.
    private String idempotencyKey;

    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
}
