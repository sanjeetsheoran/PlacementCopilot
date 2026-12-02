package com.placementcopilot.domain.repository;

import com.placementcopilot.domain.entity.Subtopic;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubtopicRepository extends JpaRepository<Subtopic, UUID> {
    List<Subtopic> findByTopicIdAndActiveTrueOrderByDisplayOrderAscTitleAsc(UUID topicId);

    List<Subtopic> findByTopicIdInAndActiveTrueOrderByDisplayOrderAscTitleAsc(List<UUID> topicIds);

    List<Subtopic> findByTopicIdOrderByDisplayOrderAscTitleAsc(UUID topicId);

    boolean existsByTopicIdAndTitleIgnoreCase(UUID topicId, String title);

    long countByTopicIdAndActiveTrue(UUID topicId);
}
