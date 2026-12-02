package com.placementcopilot.domain.repository;

import com.placementcopilot.domain.entity.LearningResource;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LearningResourceRepository extends JpaRepository<LearningResource, UUID> {
    List<LearningResource> findByTopicIdAndActiveTrueOrderByDisplayOrderAsc(UUID topicId);

    List<LearningResource> findByTopicIdInAndActiveTrueOrderByDisplayOrderAsc(List<UUID> topicIds);

    List<LearningResource> findByTopicIdOrderByDisplayOrderAscTitleAsc(UUID topicId);

    List<LearningResource> findBySubtopicId(UUID subtopicId);
}
