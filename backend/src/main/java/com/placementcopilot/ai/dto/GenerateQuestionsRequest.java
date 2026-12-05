package com.placementcopilot.ai.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;

public record GenerateQuestionsRequest(
        UUID domainId,
        @NotNull(message = "topicId is required")
        UUID topicId,
        UUID subtopicId,
        @NotBlank(message = "questionType is required")
        @Pattern(regexp = "MCQ|CONCEPTUAL|CODING|SCENARIO", message = "questionType must be MCQ, CONCEPTUAL, CODING, or SCENARIO")
        String questionType,
        @NotBlank(message = "difficulty is required")
        @Pattern(regexp = "BEGINNER|INTERMEDIATE|ADVANCED", message = "difficulty must be BEGINNER, INTERMEDIATE, or ADVANCED")
        String difficulty,
        @NotNull(message = "count is required")
        @Min(value = 1, message = "count must be at least 1")
        @Max(value = 10, message = "count must not exceed 10")
        Integer count
) {
}
