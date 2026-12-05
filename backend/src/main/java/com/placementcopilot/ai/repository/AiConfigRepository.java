package com.placementcopilot.ai.repository;

import com.placementcopilot.ai.entity.AiConfig;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiConfigRepository extends JpaRepository<AiConfig, UUID> {

    Optional<AiConfig> findByFeatureKey(String featureKey);

    List<AiConfig> findAllByOrderByFeatureKeyAsc();
}
