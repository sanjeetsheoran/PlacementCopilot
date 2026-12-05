package com.placementcopilot.ai.dto;

import java.util.List;

public record MockInterviewSessionDto(
        AiSessionSummaryDto session,
        String difficulty,
        String targetRole,
        int totalQuestions,
        int currentQuestionNumber,
        String question,
        List<String> expectedFocusAreas,
        List<String> hintsAvailable
) {
}
