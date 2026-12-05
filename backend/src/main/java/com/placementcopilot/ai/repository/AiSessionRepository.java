package com.placementcopilot.ai.repository;

import com.placementcopilot.ai.entity.AiSession;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AiSessionRepository extends JpaRepository<AiSession, UUID> {

    @Query("""
            SELECT s FROM AiSession s
            LEFT JOIN FETCH s.domain
            LEFT JOIN FETCH s.topic
            WHERE s.id = :sessionId AND s.userId = :userId
            """)
    Optional<AiSession> findByIdAndUserIdWithRelations(
            @Param("sessionId") UUID sessionId,
            @Param("userId") UUID userId
    );

    @Query(
            value = """
                    SELECT s FROM AiSession s
                    LEFT JOIN FETCH s.domain
                    LEFT JOIN FETCH s.topic
                    WHERE s.userId = :userId
                    ORDER BY s.updatedAt DESC, s.createdAt DESC
                    """,
            countQuery = "SELECT COUNT(s) FROM AiSession s WHERE s.userId = :userId"
    )
    Page<AiSession> findByUserIdWithRelations(@Param("userId") UUID userId, Pageable pageable);

    @Query(
            value = """
                    SELECT s FROM AiSession s
                    LEFT JOIN FETCH s.domain
                    LEFT JOIN FETCH s.topic
                    WHERE s.userId = :userId AND s.sessionType = :sessionType
                    ORDER BY s.updatedAt DESC, s.createdAt DESC
                    """,
            countQuery = "SELECT COUNT(s) FROM AiSession s WHERE s.userId = :userId AND s.sessionType = :sessionType"
    )
    Page<AiSession> findByUserIdAndSessionTypeWithRelations(
            @Param("userId") UUID userId,
            @Param("sessionType") String sessionType,
            Pageable pageable
    );
}
