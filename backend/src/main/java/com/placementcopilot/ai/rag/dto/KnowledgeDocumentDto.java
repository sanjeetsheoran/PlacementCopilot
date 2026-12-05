package com.placementcopilot.ai.rag.dto;

import java.time.Instant;
import java.util.UUID;

public record KnowledgeDocumentDto(
        UUID id,
        String title,
        String sourceType,
        String sha256Checksum,
        UUID domainId,
        String domainName,
        UUID topicId,
        String topicTitle,
        int chunkCount,
        String status,
        boolean duplicateSkipped,
        Instant createdAt
) {
}
