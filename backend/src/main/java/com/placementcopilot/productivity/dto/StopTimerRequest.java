package com.placementcopilot.productivity.dto;

import jakarta.validation.constraints.Size;

public record StopTimerRequest(
        @Size(max = 4000, message = "Notes must not exceed 4000 characters")
        String notes
) {
}
