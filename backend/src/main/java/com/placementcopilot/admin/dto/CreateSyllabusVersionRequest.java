package com.placementcopilot.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateSyllabusVersionRequest(
        @NotBlank(message = "Version code is required")
        @Size(min = 2, max = 50, message = "Version code must be 2 to 50 characters")
        String versionCode,

        @NotBlank(message = "Title is required")
        @Size(min = 2, max = 150, message = "Title must be 2 to 150 characters")
        String title,

        String description,

        UUID cloneFromVersionId
) {
}
