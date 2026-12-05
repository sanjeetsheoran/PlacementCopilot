package com.placementcopilot.ai.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record StartMockInterviewRequest(
        @NotNull(message = "domainId is required")
        UUID domainId,
        UUID topicId,
        @NotBlank(message = "difficulty is required")
        @Pattern(regexp = "BEGINNER|INTERMEDIATE|ADVANCED", message = "difficulty must be BEGINNER, INTERMEDIATE, or ADVANCED")
        String difficulty,
        @Size(max = 120, message = "targetRole must not exceed 120 characters")
        String targetRole,
        @NotNull(message = "questionCount is required")
        @Min(value = 3, message = "questionCount must be at least 3")
        @Max(value = 10, message = "questionCount must not exceed 10")
        Integer questionCount,
        @Size(max = 15, message = "previousTurns must not exceed 15 items")
        List<@Valid InterviewTurnHistoryItem> previousTurns
) {
    public StartMockInterviewRequest(
            UUID domainId,
            UUID topicId,
            String difficulty,
            String targetRole,
            Integer questionCount
    ) {
        this(domainId, topicId, difficulty, targetRole, questionCount, null);
    }
}
