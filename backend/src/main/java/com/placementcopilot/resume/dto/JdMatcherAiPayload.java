package com.placementcopilot.resume.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record JdMatcherAiPayload(
        @NotNull @Min(0) @Max(100) Integer matchPercentage,
        @NotNull @Min(0) @Max(100) Integer overallScore,
        @NotNull List<String> matchedSkills,
        @NotNull List<String> missingSkills,
        @NotNull @Valid List<TailoredBullet> tailoredBullets,
        @NotNull List<String> recommendedTopicSlugs,
        @NotEmpty List<@NotBlank String> actionPlan
) {
    public record TailoredBullet(
            @NotBlank String targetSection,
            @NotBlank String suggestion
    ) {
    }
}
