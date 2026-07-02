package com.kibo.dropservice.service;

import com.kibo.dropservice.dto.DropResponse;
import com.kibo.dropservice.entity.Drop;
import com.kibo.dropservice.exception.DropNotFoundException;
import com.kibo.dropservice.repository.DropRepository;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
public class DropService {

    private final DropRepository dropRepository;

    public DropService(DropRepository dropRepository) {
        this.dropRepository = dropRepository;
    }

    /**
     * Cached read path (cache-aside, 5s TTL - see RedisConfig). Reads vastly
     * outnumber writes while a drop is live ("is it still available?" polling),
     * so this is where Redis earns its place. Writes never go through the
     * cache; they mutate MySQL directly via the atomic repository methods and
     * evict this key so the next read is fresh.
     */
    @Cacheable(value = "drops", key = "#dropId")
    public DropResponse getDrop(Long dropId) {
        Drop drop = dropRepository.findById(dropId)
                .orElseThrow(() -> new DropNotFoundException("Drop " + dropId + " not found"));
        return DropResponse.from(drop);
    }
}
