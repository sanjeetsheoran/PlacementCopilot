package com.placementcopilot.ai.repository;

import com.placementcopilot.ai.entity.AiEvaluation;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AiEvaluationRepository extends JpaRepository<AiEvaluation, UUID> {

    @Query(
            value = """
                    SELECT e FROM AiEvaluation e
                    LEFT JOIN FETCH e.topic
                    WHERE e.userId = :userId
                    ORDER BY e.createdAt DESC
                    """,
            countQuery = "SELECT COUNT(e) FROM AiEvaluation e WHERE e.userId = :userId"
    )
    Page<AiEvaluation> findByUserIdWithTopicOrderByCreatedAtDesc(@Param("userId") UUID userId, Pageable pageable);

    @Query("""
            SELECT e FROM AiEvaluation e
            LEFT JOIN FETCH e.topic
            WHERE e.session.id = :sessionId AND e.userId = :userId
            ORDER BY e.createdAt ASC
            """)
    List<AiEvaluation> findBySessionIdAndUserIdOrderByCreatedAtAsc(
            @Param("sessionId") UUID sessionId,
            @Param("userId") UUID userId
    );
}
