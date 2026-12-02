package com.placementcopilot.admin.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CreateTopicRequest(
        @NotBlank(message = "Slug is required")
        @Size(min = 2, max = 120, message = "Slug must be 2 to 120 characters")
        @Pattern(regexp = "^[a-z0-9-]+$", message = "Slug must contain lowercase letters, numbers, and hyphens only")
        String slug,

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

        Boolean active,

        @Valid
        List<DomainAssignmentItem> domainAssignments
) {
    public record DomainAssignmentItem(
            @NotNull(message = "domainId is required")
            UUID domainId,

            @NotNull(message = "syllabusVersionId is required")
            UUID syllabusVersionId,

            @NotNull(message = "displayOrder is required")
            @Min(value = 0, message = "displayOrder must be >= 0")
            Integer displayOrder,

            boolean core
    ) {
    }
}
