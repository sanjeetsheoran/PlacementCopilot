package com.placementcopilot.admin.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateSubtopicRequest(
        @NotBlank(message = "Subtopic title is required")
        @Size(min = 2, max = 200, message = "Title must be 2 to 200 characters")
        String title,

        String description,

        @NotNull(message = "Display order is required")
        @Min(value = 0, message = "Display order must be >= 0")
        Integer displayOrder,

        @NotNull(message = "Estimated minutes is required")
        @Min(value = 1, message = "Estimated minutes must be at least 1")
        Integer estimatedMinutes,

        @NotNull(message = "Active flag is required")
        Boolean active
) {
}
