package com.placementcopilot.resume.dto;

import java.time.Instant;
import java.util.UUID;

public record ResumeSummaryDto(
        UUID id,
        String originalFilename,
        String contentType,
        long fileSizeBytes,
        boolean primary,
        int textLength,
        Instant createdAt,
        Instant updatedAt
) {
}
