package com.placementcopilot.admin.dto;

import java.util.List;
import java.util.UUID;

public record SyllabusValidationReportDto(
        UUID syllabusVersionId,
        String versionCode,
        boolean valid,
        int mappedDomainTopicCount,
        int uniqueTopicCount,
        List<SyllabusValidationIssueDto> issues
) {
}
