package com.placementcopilot.ai.repository;

import com.placementcopilot.ai.entity.UserTopicBlueprint;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserTopicBlueprintRepository extends JpaRepository<UserTopicBlueprint, UUID> {

    Optional<UserTopicBlueprint> findByUserIdAndTopicId(UUID userId, UUID topicId);
}
