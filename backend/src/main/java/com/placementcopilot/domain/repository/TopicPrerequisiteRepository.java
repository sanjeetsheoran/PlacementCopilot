package com.placementcopilot.domain.repository;

import com.placementcopilot.domain.entity.TopicPrerequisite;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TopicPrerequisiteRepository extends JpaRepository<TopicPrerequisite, UUID> {

    @Query("""
            SELECT tp FROM TopicPrerequisite tp
            JOIN FETCH tp.topic t
            JOIN FETCH tp.prerequisiteTopic p
            WHERE t.id = :topicId AND p.active = TRUE
            """)
    List<TopicPrerequisite> findActivePrerequisitesForTopic(@Param("topicId") UUID topicId);

    @Query("""
            SELECT tp FROM TopicPrerequisite tp
            JOIN FETCH tp.topic t
            JOIN FETCH tp.prerequisiteTopic p
            WHERE t.id IN :topicIds AND p.active = TRUE
            """)
    List<TopicPrerequisite> findActivePrerequisitesForTopics(@Param("topicIds") List<UUID> topicIds);

    @Query("""
            SELECT tp FROM TopicPrerequisite tp
            JOIN FETCH tp.topic t
            JOIN FETCH tp.prerequisiteTopic p
            ORDER BY t.title ASC, p.title ASC
            """)
    List<TopicPrerequisite> findAllWithTopics();

    boolean existsByTopicIdAndPrerequisiteTopicId(UUID topicId, UUID prerequisiteTopicId);
}
