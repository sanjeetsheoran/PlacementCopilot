package com.placementcopilot.admin.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record UpdateTopicRequest(
        @NotBlank(message = "Title is required")
        @Size(min = 2, max = 180, message = "Title must be 2 to 180 characters")
        String title,

        String description,

        @NotNull(message = "Weight is required")
        @DecimalMin(value = "0.01", message = "Weight must be greater than zero")
        BigDecimal weight,

        @NotNull(message = "Estimated hours is required")
        @DecimalMin(value = "0.10", message = "Estimated hours must be greater than zero")
        BigDecimal estimatedHours,

        @NotBlank(message = "Difficulty is required")
        @Pattern(regexp = "^(BEGINNER|INTERMEDIATE|ADVANCED)$", message = "Difficulty must be BEGINNER, INTERMEDIATE, or ADVANCED")
        String difficulty,

        @NotNull(message = "Active flag is required")
        Boolean active
) {
}
