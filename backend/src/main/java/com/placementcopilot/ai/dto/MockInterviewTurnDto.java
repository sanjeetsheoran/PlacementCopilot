package com.placementcopilot.ai.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record MockInterviewTurnDto(
        UUID sessionId,
        AiEvaluationDto evaluation,
        String nextQuestion,
        List<String> nextExpectedFocusAreas,
        List<String> nextHints,
        int currentQuestionNumber,
        int totalQuestions,
        boolean sessionCompleted,
        InterviewSummaryReport summaryReport
) {
    public record InterviewSummaryReport(
            BigDecimal averageScore,
            int questionsAnswered,
            String summaryMessage,
            int technicalDepthScore,
            int clarityScore,
            int edgeCaseHandlingScore,
            List<String> actionableImprovements
    ) {
    }
}
