package com.placementcopilot.resume.dto;

import java.util.UUID;

public record SkillGapTopicMatchDto(
        String skillGap,
        UUID topicId,
        String topicSlug,
        String topicTitle,
        String domainName
) {
}
