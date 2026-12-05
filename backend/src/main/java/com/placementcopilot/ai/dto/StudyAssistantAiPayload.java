package com.placementcopilot.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record StudyAssistantAiPayload(
        @NotBlank(message = "answer must not be blank")
        String answer,
        @NotEmpty(message = "keyConcepts must not be empty")
        List<@NotBlank String> keyConcepts,
        @NotEmpty(message = "followUpSuggestions must not be empty")
        List<@NotBlank String> followUpSuggestions,
        @NotBlank(message = "practicePrompt must not be blank")
        String practicePrompt,
        @NotNull(message = "citedSourceIds must not be null")
        List<String> citedSourceIds
) {
}
