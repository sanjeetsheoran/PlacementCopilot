package com.placementcopilot.ai.core;

public record GeminiGenerateResult(
        String rawText,
        String modelUsed,
        int promptTokens,
        int completionTokens,
        int totalTokens
) {
}
