package com.placementcopilot.ai.dto;

import com.placementcopilot.ai.rag.dto.RagCitationDto;
import java.util.List;
import java.util.UUID;

public record GeneratedQuestionsDto(
        UUID sessionId,
        UUID topicId,
        String topicTitle,
        String difficulty,
        List<GeneratedQuestionDto> questions,
        List<RagCitationDto> verifiedCitations
) {
    public record GeneratedQuestionDto(
            String id,
            String type,
            String prompt,
            List<String> options,
            String correctAnswer,
            String explanation,
            List<String> hints
    ) {
    }
}
