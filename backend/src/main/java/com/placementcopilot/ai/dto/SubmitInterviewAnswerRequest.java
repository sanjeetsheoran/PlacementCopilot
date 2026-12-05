package com.placementcopilot.ai.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record SubmitInterviewAnswerRequest(
        @Size(max = 4000, message = "questionText must not exceed 4000 characters")
        String questionText,
        @NotBlank(message = "userAnswer is required")
        @Size(min = 10, max = 8000, message = "userAnswer must be between 10 and 8000 characters")
        String userAnswer,
        @Size(max = 15, message = "previousTurns must not exceed 15 items")
        List<@Valid InterviewTurnHistoryItem> previousTurns
) {
    public SubmitInterviewAnswerRequest(String questionText, String userAnswer) {
        this(questionText, userAnswer, null);
    }
}
