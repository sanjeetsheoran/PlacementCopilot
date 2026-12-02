package com.placementcopilot.domain.dto;

import java.util.List;
import java.util.UUID;

public record DomainSyllabusDto(
        DomainSummaryDto domain,
        UUID syllabusVersionId,
        String syllabusVersionCode,
        String syllabusVersionTitle,
        List<SyllabusTopicDto> topics
) {
}
