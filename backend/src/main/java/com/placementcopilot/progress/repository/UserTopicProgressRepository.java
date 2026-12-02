package com.placementcopilot.progress.repository;

import com.placementcopilot.progress.entity.UserTopicProgress;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserTopicProgressRepository extends JpaRepository<UserTopicProgress, UUID> {

    Optional<UserTopicProgress> findByUserIdAndTopicId(UUID userId, UUID topicId);

    @Query("""
            SELECT utp FROM UserTopicProgress utp
            JOIN FETCH utp.topic t
            WHERE utp.userId = :userId AND t.id IN :topicIds
            """)
    List<UserTopicProgress> findByUserIdAndTopicIdIn(
            @Param("userId") UUID userId,
            @Param("topicIds") Collection<UUID> topicIds
    );

    @Query("""
            SELECT utp FROM UserTopicProgress utp
            JOIN FETCH utp.topic t
            WHERE utp.userId = :userId AND utp.status = :status AND t.active = TRUE
            ORDER BY utp.completedAt DESC, utp.updatedAt DESC
            """)
    List<UserTopicProgress> findByUserIdAndStatusOrderByCompletedAtDesc(
            @Param("userId") UUID userId,
            @Param("status") String status
    );

    List<UserTopicProgress> findByTopicId(UUID topicId);
}
