package com.placementcopilot.ai.rag.repository;

import com.placementcopilot.ai.rag.entity.KnowledgeChunk;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KnowledgeChunkRepository extends JpaRepository<KnowledgeChunk, UUID> {

    List<KnowledgeChunk> findByDocumentIdOrderByChunkIndexAsc(UUID documentId);
}
