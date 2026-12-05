package com.placementcopilot.productivity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

public record LogManualSessionRequest(
        LocalDate sessionDate,

        @NotNull(message = "durationMinutes is required")
        @Min(value = 1, message = "Duration must be at least 1 minute")
        @Max(value = 1440, message = "Duration must not exceed 1440 minutes")
        Integer durationMinutes,

        UUID domainId,
        UUID topicId,
        UUID subtopicId,

        @Size(max = 4000, message = "Notes must not exceed 4000 characters")
        String notes
) {
}
