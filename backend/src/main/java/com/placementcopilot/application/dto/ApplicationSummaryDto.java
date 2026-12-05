package com.placementcopilot.application.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ApplicationSummaryDto(
        UUID id,
        String companyName,
        String roleTitle,
        String stage,
        UUID domainId,
        String domainName,
        UUID resumeId,
        String resumeFilename,
        String jobUrl,
        String location,
        String ctcOrStipend,
        LocalDate appliedDate,
        LocalDate nextActionDate,
        String notes,
        int displayOrder,
        Instant createdAt,
        Instant updatedAt
) {
}
