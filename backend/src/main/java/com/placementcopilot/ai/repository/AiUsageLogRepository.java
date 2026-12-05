package com.placementcopilot.ai.repository;

import com.placementcopilot.ai.entity.AiUsageLog;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiUsageLogRepository extends JpaRepository<AiUsageLog, UUID> {

    long countByUserIdAndFeatureKeyAndStatusAndCreatedAtBetween(
            UUID userId,
            String featureKey,
            String status,
            Instant startInclusive,
            Instant endExclusive
    );
}
