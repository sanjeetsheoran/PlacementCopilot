package com.placementcopilot.ai.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AiMentorBriefingDto(
        UUID sessionId,
        String summary,
        List<AiMentorAiPayload.PriorityAction> priorityActions,
        List<AiMentorAiPayload.WeakTopic> weakTopics,
        String streakAdvice,
        List<String> interviewReadinessTips,
        Instant generatedAt
) {
}
