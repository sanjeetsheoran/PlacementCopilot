package com.placementcopilot.admin.dto;

import java.util.UUID;

public record DomainTopicMappingDto(
        UUID mappingId,
        UUID domainId,
        String domainName,
        String domainSlug,
        UUID topicId,
        String topicTitle,
        String topicSlug,
        UUID syllabusVersionId,
        String syllabusVersionCode,
        int displayOrder,
        boolean core
) {
}
