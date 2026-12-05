package com.placementcopilot.ai.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record GeneratedQuestionsAiPayload(
        @NotEmpty @Valid List<QuestionItem> questions,
        List<String> citedSourceIds
) {
    public record QuestionItem(
            @NotBlank String type,
            @NotBlank String prompt,
            @NotNull List<String> options,
            @NotBlank String correctAnswer,
            @NotBlank String explanation,
            @NotNull List<String> hints
    ) {
    }
}
