package com.placementcopilot.ai.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record UpdateAiConfigRequest(
        @NotBlank @Size(max = 100) String modelName,
        @Size(max = 100) String fallbackModelName,
        @NotNull @DecimalMin("0.00") @DecimalMax("2.00") BigDecimal temperature,
        @NotNull @Min(128) @Max(16384) Integer maxOutputTokens,
        @NotNull @Min(1) @Max(10000) Integer dailyUserLimit,
        @Size(max = 8000) String systemPromptOverride,
        @NotNull Boolean enabled
) {}
