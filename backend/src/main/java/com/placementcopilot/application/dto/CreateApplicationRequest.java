package com.placementcopilot.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

public record CreateApplicationRequest(
        @NotBlank(message = "companyName is required")
        @Size(max = 180, message = "companyName must not exceed 180 characters")
        String companyName,
        @NotBlank(message = "roleTitle is required")
        @Size(max = 180, message = "roleTitle must not exceed 180 characters")
        String roleTitle,
        @NotBlank(message = "stage is required")
        @Pattern(
                regexp = "WISHLIST|APPLIED|ONLINE_ASSESSMENT|INTERVIEW|OFFER|REJECTED",
                message = "Invalid application stage"
        )
        String stage,
        UUID domainId,
        UUID resumeId,
        @Size(max = 1000, message = "jobUrl must not exceed 1000 characters")
        String jobUrl,
        @Size(max = 150, message = "location must not exceed 150 characters")
        String location,
        @Size(max = 120, message = "ctcOrStipend must not exceed 120 characters")
        String ctcOrStipend,
        LocalDate appliedDate,
        LocalDate nextActionDate,
        @Size(max = 5000, message = "notes must not exceed 5000 characters")
        String notes
) {
}
