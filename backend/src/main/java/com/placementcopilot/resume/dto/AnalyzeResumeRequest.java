package com.placementcopilot.resume.dto;

import jakarta.validation.constraints.Size;

public record AnalyzeResumeRequest(
        @Size(max = 150, message = "targetRole must not exceed 150 characters")
        String targetRole
) {
}
