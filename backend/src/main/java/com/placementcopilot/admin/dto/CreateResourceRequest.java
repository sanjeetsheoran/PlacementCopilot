package com.placementcopilot.admin.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.hibernate.validator.constraints.URL;

public record CreateResourceRequest(
        @NotNull(message = "topicId is required")
        UUID topicId,

        UUID subtopicId,

        @NotBlank(message = "Title is required")
        @Size(min = 2, max = 200, message = "Title must be 2 to 200 characters")
        String title,

        @NotBlank(message = "Resource type is required")
        @Pattern(regexp = "^(ARTICLE|VIDEO|DOCUMENTATION|PRACTICE|NOTES)$", message = "Invalid resource type")
        String resourceType,

        @NotBlank(message = "URL is required")
        @URL(message = "Must be a valid URL")
        @Size(max = 1000, message = "URL must not exceed 1000 characters")
        String url,

        @NotBlank(message = "Difficulty is required")
        @Pattern(regexp = "^(BEGINNER|INTERMEDIATE|ADVANCED)$", message = "Invalid difficulty")
        String difficulty,

        @NotNull(message = "Display order is required")
        @Min(value = 0, message = "Display order must be >= 0")
        Integer displayOrder
) {
}
