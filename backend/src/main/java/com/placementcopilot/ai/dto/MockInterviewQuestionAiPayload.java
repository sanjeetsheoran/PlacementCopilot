package com.placementcopilot.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record MockInterviewQuestionAiPayload(
        @NotBlank(message = "question must not be blank")
        String question,
        @NotEmpty(message = "expectedFocusAreas must not be empty")
        List<@NotBlank String> expectedFocusAreas,
        @NotNull(message = "hintsAvailable must not be null")
        List<String> hintsAvailable
) {
}
