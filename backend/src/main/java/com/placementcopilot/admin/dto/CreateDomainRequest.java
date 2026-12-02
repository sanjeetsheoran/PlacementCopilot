package com.placementcopilot.admin.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreateDomainRequest(
        @NotBlank(message = "Slug is required")
        @Size(min = 2, max = 80, message = "Slug must be 2 to 80 characters")
        @Pattern(regexp = "^[a-z0-9-]+$", message = "Slug must contain lowercase letters, numbers, and hyphens only")
        String slug,

        @NotBlank(message = "Name is required")
        @Size(min = 2, max = 120, message = "Name must be 2 to 120 characters")
        String name,

        @NotBlank(message = "Description is required")
        String description,

        boolean mandatory,

        @NotNull(message = "Default readiness weight is required")
        @DecimalMin(value = "0.01", message = "Default readiness weight must be greater than zero")
        BigDecimal defaultReadinessWeight,

        @NotNull(message = "Display order is required")
        @Min(value = 0, message = "Display order must be >= 0")
        Integer displayOrder,

        Boolean active
) {
}
