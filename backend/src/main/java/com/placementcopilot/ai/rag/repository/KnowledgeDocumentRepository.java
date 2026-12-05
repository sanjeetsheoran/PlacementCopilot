package com.placementcopilot.ai.rag.repository;

import com.placementcopilot.ai.rag.entity.KnowledgeDocument;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface KnowledgeDocumentRepository extends JpaRepository<KnowledgeDocument, UUID> {

    Optional<KnowledgeDocument> findBySha256Checksum(String sha256Checksum);

    @Query("""
            SELECT d FROM KnowledgeDocument d
            LEFT JOIN FETCH d.domain
            LEFT JOIN FETCH d.topic
            ORDER BY d.createdAt DESC
            """)
    List<KnowledgeDocument> findAllWithRelationsOrderByCreatedAtDesc();
}
