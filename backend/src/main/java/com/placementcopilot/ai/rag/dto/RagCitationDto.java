package com.placementcopilot.ai.rag.dto;

import java.util.UUID;

public record RagCitationDto(
        String sourceId,
        UUID documentId,
        String documentTitle,
        int chunkIndex,
        String snippet,
        double similarity
) {
}
