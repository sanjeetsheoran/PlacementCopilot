package com.placementcopilot.ai.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record AnswerEvaluationAiPayload(
        @NotNull @Min(0) @Max(100) Integer overallScore,
        @NotNull @Valid RubricScoresDto rubricScores,
        @NotEmpty List<@NotBlank String> strengths,
        @NotNull List<String> gaps,
        @NotBlank String idealAnswerOutline,
        @NotBlank String followUpQuestion
) {
}
