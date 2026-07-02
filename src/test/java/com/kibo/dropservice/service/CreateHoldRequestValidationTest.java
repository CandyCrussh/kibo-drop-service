package com.kibo.dropservice.service;

import com.kibo.dropservice.dto.CreateHoldRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Bean Validation runs in-process against jakarta.validation - no Spring
 * context or live infra needed, keeping this fast and infra-free.
 */
class CreateHoldRequestValidationTest {

    private final Validator validator;

    CreateHoldRequestValidationTest() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            this.validator = factory.getValidator();
        }
    }

    @Test
    void rejectsZeroQuantity() {
        CreateHoldRequest req = new CreateHoldRequest();
        req.setCustomerId("cust-1");
        req.setQuantity(0);

        Set<ConstraintViolation<CreateHoldRequest>> violations = validator.validate(req);
        assertFalse(violations.isEmpty());
    }

    @Test
    void rejectsNegativeQuantity() {
        CreateHoldRequest req = new CreateHoldRequest();
        req.setCustomerId("cust-1");
        req.setQuantity(-5);

        Set<ConstraintViolation<CreateHoldRequest>> violations = validator.validate(req);
        assertFalse(violations.isEmpty());
    }

    @Test
    void rejectsBlankCustomerId() {
        CreateHoldRequest req = new CreateHoldRequest();
        req.setCustomerId("  ");
        req.setQuantity(1);

        Set<ConstraintViolation<CreateHoldRequest>> violations = validator.validate(req);
        assertFalse(violations.isEmpty());
    }

    @Test
    void acceptsValidRequest() {
        CreateHoldRequest req = new CreateHoldRequest();
        req.setCustomerId("cust-1");
        req.setQuantity(2);

        Set<ConstraintViolation<CreateHoldRequest>> violations = validator.validate(req);
        assertTrue(violations.isEmpty());
    }
}
