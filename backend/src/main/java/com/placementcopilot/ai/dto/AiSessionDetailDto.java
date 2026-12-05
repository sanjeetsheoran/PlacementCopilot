package com.placementcopilot.ai.dto;

import java.util.List;

public record AiSessionDetailDto(
        AiSessionSummaryDto session,
        List<AiMessageDto> messages,
        List<AiEvaluationDto> evaluations
) {
}
