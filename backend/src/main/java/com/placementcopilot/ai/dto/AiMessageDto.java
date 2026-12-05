package com.placementcopilot.ai.dto;

import com.placementcopilot.ai.rag.dto.RagCitationDto;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AiMessageDto(
        UUID id,
        String role,
        String content,
        String structuredPayloadJson,
        List<String> citations,
        List<RagCitationDto> verifiedCitations,
        int sequenceNumber,
        Instant createdAt
) {
}
