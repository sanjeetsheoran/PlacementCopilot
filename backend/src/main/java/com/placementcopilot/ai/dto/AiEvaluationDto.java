package com.placementcopilot.ai.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AiEvaluationDto(
        UUID id,
        UUID sessionId,
        UUID topicId,
        String topicTitle,
        String evaluationType,
        String questionText,
        String userAnswer,
        BigDecimal overallScore,
        RubricScoresDto rubricScores,
        List<String> strengths,
        List<String> gaps,
        String idealAnswerOutline,
        String followUpQuestion,
        String modelUsed,
        Instant createdAt
) {
}
