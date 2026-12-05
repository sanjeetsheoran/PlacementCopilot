package com.placementcopilot.productivity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

public record CreateCustomGoalRequest(
        LocalDate goalDate,

        @NotBlank(message = "Goal title is required")
        @Size(min = 2, max = 255, message = "Goal title must be 2 to 255 characters")
        String title,

        UUID domainId,

        UUID topicId,

        @Min(value = 1, message = "Target minutes must be at least 1")
        @Max(value = 1440, message = "Target minutes must not exceed 1440")
        Integer targetMinutes
) {
}
