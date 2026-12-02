package com.placementcopilot.progress.service;

import com.placementcopilot.progress.dto.ReadinessSummaryDto;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * In-memory readiness snapshot cache for single-instance execution (keyed by userId).
 * Can be swapped for a Redis-backed implementation behind ReadinessCacheService.
 */
@Service
public class InMemoryReadinessCacheService implements ReadinessCacheService {

    private final ConcurrentHashMap<UUID, ReadinessSummaryDto> cache = new ConcurrentHashMap<>();

    @Override
    public Optional<ReadinessSummaryDto> get(UUID userId) {
        return Optional.ofNullable(cache.get(userId));
    }

    @Override
    public void put(UUID userId, ReadinessSummaryDto summary) {
        if (cache.size() > 2048) {
            cache.clear();
        }
        cache.put(userId, summary);
    }

    @Override
    public void evict(UUID userId) {
        cache.remove(userId);
    }

    @Override
    public void evictAll() {
        cache.clear();
    }
}
