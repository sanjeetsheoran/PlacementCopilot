package com.placementcopilot.ai.dto;

import com.placementcopilot.ai.rag.dto.RagCitationDto;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record StudyAssistantReplyDto(
        UUID sessionId,
        UUID messageId,
        String answer,
        List<String> keyConcepts,
        List<String> followUpSuggestions,
        String practicePrompt,
        List<String> citedSourceIds,
        List<RagCitationDto> verifiedCitations,
        Instant createdAt
) {
}
