package com.placementcopilot.ai.dto;

import jakarta.validation.constraints.Size;

public record InterviewTurnHistoryItem(
        @Size(max = 4000, message = "question must not exceed 4000 characters")
        String question,
        @Size(max = 8000, message = "answer must not exceed 8000 characters")
        String answer
) {
}
