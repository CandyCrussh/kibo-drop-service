package com.kibo.dropservice.service;

import com.kibo.dropservice.entity.Drop;
import com.kibo.dropservice.repository.DropRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Seeds a few drops on startup so the API is immediately usable, per the
 * assignment's "seed a few drops on startup" requirement.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private final DropRepository dropRepository;

    public DataSeeder(DropRepository dropRepository) {
        this.dropRepository = dropRepository;
    }

    @Override
    public void run(String... args) {
        if (dropRepository.count() > 0) {
            return;
        }
        dropRepository.save(new Drop("Sneaker Release - Air Wave 3", 5, new BigDecimal("149.99"), Instant.now(), 120));
        dropRepository.save(new Drop("Concert Tickets - Rooftop Sessions", 20, new BigDecimal("75.00"), Instant.now(), 180));
        dropRepository.save(new Drop("Chef's Table - Saturday 8PM", 2, new BigDecimal("250.00"), Instant.now(), 60));
    }
}
