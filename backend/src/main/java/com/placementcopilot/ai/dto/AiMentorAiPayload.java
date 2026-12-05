package com.placementcopilot.ai.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record AiMentorAiPayload(
        @NotBlank String summary,
        @NotEmpty @Valid List<PriorityAction> priorityActions,
        @NotNull @Valid List<WeakTopic> weakTopics,
        @NotBlank String streakAdvice,
        @NotEmpty List<@NotBlank String> interviewReadinessTips
) {
    public record PriorityAction(
            @NotBlank String title,
            @NotBlank String reason,
            @NotBlank String actionType
    ) {
    }

    public record WeakTopic(
            @NotBlank String topicTitle,
            @NotBlank String observation
    ) {
    }
}
