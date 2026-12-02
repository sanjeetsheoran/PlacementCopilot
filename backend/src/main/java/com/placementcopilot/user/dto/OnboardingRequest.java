package com.placementcopilot.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record OnboardingRequest(
        @NotNull(message = "selectedDomainIds is required")
        List<@NotNull(message = "selectedDomainIds must not contain null entries") UUID> selectedDomainIds,

        @Size(max = 150, message = "Target role must not exceed 150 characters")
        String targetRole,

        @Min(value = 15, message = "Daily study target must be at least 15 minutes")
        @Max(value = 720, message = "Daily study target must not exceed 720 minutes")
        Integer dailyStudyMinutesTarget
) {
}
