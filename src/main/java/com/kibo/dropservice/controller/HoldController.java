package com.kibo.dropservice.controller;

import com.kibo.dropservice.dto.CreateHoldRequest;
import com.kibo.dropservice.dto.HoldResponse;
import com.kibo.dropservice.entity.Hold;
import com.kibo.dropservice.service.HoldService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class HoldController {

    private final HoldService holdService;

    public HoldController(HoldService holdService) {
        this.holdService = holdService;
    }

    @PostMapping("/drops/{dropId}/holds")
    public ResponseEntity<HoldResponse> createHold(@PathVariable Long dropId,
                                                     @Valid @RequestBody CreateHoldRequest request) {
        Hold hold = holdService.createHold(dropId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(HoldResponse.from(hold));
    }

    @PostMapping("/holds/{id}/confirm")
    public ResponseEntity<HoldResponse> confirmHold(@PathVariable Long id) {
        Hold hold = holdService.confirmHold(id);
        return ResponseEntity.ok(HoldResponse.from(hold));
    }

    @PostMapping("/holds/{id}/cancel")
    public ResponseEntity<HoldResponse> cancelHold(@PathVariable Long id) {
        Hold hold = holdService.cancelHold(id);
        return ResponseEntity.ok(HoldResponse.from(hold));
    }
}
