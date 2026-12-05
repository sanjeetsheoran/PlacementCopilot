package com.placementcopilot.ai.rag.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record IngestKnowledgeTextRequest(
        @NotBlank(message = "title is required")
        @Size(max = 255, message = "title must not exceed 255 characters")
        String title,
        @NotBlank(message = "sourceType is required")
        @Pattern(regexp = "MARKDOWN|SYLLABUS", message = "sourceType must be MARKDOWN or SYLLABUS")
        String sourceType,
        @NotBlank(message = "content is required")
        @Size(min = 20, max = 500000, message = "content must be between 20 and 500000 characters")
        String content,
        UUID domainId,
        UUID topicId
) {
}
