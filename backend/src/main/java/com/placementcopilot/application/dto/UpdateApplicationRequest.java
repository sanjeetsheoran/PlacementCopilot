package com.placementcopilot.application.dto;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

public record UpdateApplicationRequest(
        @Size(max = 180, message = "companyName must not exceed 180 characters")
        String companyName,
        @Size(max = 180, message = "roleTitle must not exceed 180 characters")
        String roleTitle,
        UUID domainId,
        UUID resumeId,
        Boolean clearDomain,
        Boolean clearResume,
        @Size(max = 1000, message = "jobUrl must not exceed 1000 characters")
        String jobUrl,
        @Size(max = 150, message = "location must not exceed 150 characters")
        String location,
        @Size(max = 120, message = "ctcOrStipend must not exceed 120 characters")
        String ctcOrStipend,
        LocalDate appliedDate,
        LocalDate nextActionDate,
        @Size(max = 5000, message = "notes must not exceed 5000 characters")
        String notes,
        Integer displayOrder
) {
}
