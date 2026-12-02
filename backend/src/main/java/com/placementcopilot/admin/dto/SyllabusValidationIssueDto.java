package com.placementcopilot.admin.dto;

import java.util.UUID;

public record SyllabusValidationIssueDto(
        String code,
        String message,
        String entityType,
        UUID entityId,
        String entityLabel
) {
}
