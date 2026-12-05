package com.placementcopilot.ai.repository;

import com.placementcopilot.ai.entity.AiMessage;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AiMessageRepository extends JpaRepository<AiMessage, UUID> {

    List<AiMessage> findBySessionIdOrderBySequenceNumberAsc(UUID sessionId);

    List<AiMessage> findTop12BySessionIdOrderBySequenceNumberDesc(UUID sessionId);

    @Query("SELECT COALESCE(MAX(m.sequenceNumber), 0) FROM AiMessage m WHERE m.session.id = :sessionId")
    int findMaxSequenceNumber(@Param("sessionId") UUID sessionId);

    Optional<AiMessage> findFirstBySessionIdAndRoleOrderBySequenceNumberDesc(UUID sessionId, String role);
}
