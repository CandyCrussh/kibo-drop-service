package com.kibo.dropservice.controller;

import com.kibo.dropservice.dto.DropResponse;
import com.kibo.dropservice.service.DropService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/drops")
public class DropController {

    private final DropService dropService;

    public DropController(DropService dropService) {
        this.dropService = dropService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<DropResponse> getDrop(@PathVariable Long id) {
        return ResponseEntity.ok(dropService.getDrop(id));
    }
}
