package com.placementcopilot.progress.repository;

import com.placementcopilot.progress.entity.UserSubtopicProgress;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserSubtopicProgressRepository extends JpaRepository<UserSubtopicProgress, UUID> {

    Optional<UserSubtopicProgress> findByUserIdAndSubtopicId(UUID userId, UUID subtopicId);

    @Query("""
            SELECT usp FROM UserSubtopicProgress usp
            JOIN FETCH usp.subtopic s
            WHERE usp.userId = :userId AND s.id IN :subtopicIds
            """)
    List<UserSubtopicProgress> findByUserIdAndSubtopicIdIn(
            @Param("userId") UUID userId,
            @Param("subtopicIds") Collection<UUID> subtopicIds
    );

    boolean existsBySubtopicId(UUID subtopicId);
}
