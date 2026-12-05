package com.placementcopilot.application.dto;

import java.util.List;

public record ApplicationDetailDto(
        ApplicationSummaryDto application,
        List<ApplicationEventDto> events
) {
}
