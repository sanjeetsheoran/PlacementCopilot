package com.placementcopilot.progress.service;

import com.placementcopilot.progress.dto.ReadinessSummaryDto;
import java.util.Optional;
import java.util.UUID;

public interface ReadinessCacheService {

    Optional<ReadinessSummaryDto> get(UUID userId);

    void put(UUID userId, ReadinessSummaryDto summary);

    void evict(UUID userId);

    void evictAll();
}
