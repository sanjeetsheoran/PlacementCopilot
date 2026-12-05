package com.placementcopilot.resume.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record ResumeAnalyzerAiPayload(
        @NotNull @Min(0) @Max(100) Integer atsScore,
        @NotNull @Min(0) @Max(100) Integer overallScore,
        @NotEmpty List<@NotBlank String> strengths,
        @NotNull List<String> weaknesses,
        @NotNull List<String> missingSections,
        @NotNull @Valid List<BulletImprovement> bulletImprovements,
        @NotNull List<String> recommendedKeywords,
        @NotNull @Valid List<SectionFeedback> sectionFeedback
) {
    public record BulletImprovement(
            @NotBlank String original,
            @NotBlank String improved,
            @NotBlank String reason
    ) {
    }

    public record SectionFeedback(
            @NotBlank String section,
            @NotNull @Min(0) @Max(100) Integer score,
            @NotBlank String feedback
    ) {
    }
}
