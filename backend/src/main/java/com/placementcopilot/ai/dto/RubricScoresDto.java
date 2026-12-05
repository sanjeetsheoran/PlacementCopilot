package com.placementcopilot.ai.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record RubricScoresDto(
        @NotNull @Min(0) @Max(25) Integer accuracy,
        @NotNull @Min(0) @Max(25) Integer completeness,
        @NotNull @Min(0) @Max(25) Integer clarity,
        @NotNull @Min(0) @Max(25) Integer depth
) {
}
