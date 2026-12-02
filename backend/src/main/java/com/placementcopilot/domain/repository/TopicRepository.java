package com.placementcopilot.domain.repository;

import com.placementcopilot.domain.entity.Topic;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TopicRepository extends JpaRepository<Topic, UUID> {
    List<Topic> findAllByOrderByTitleAsc();

    Optional<Topic> findBySlugIgnoreCase(String slug);

    boolean existsBySlugIgnoreCase(String slug);
}
