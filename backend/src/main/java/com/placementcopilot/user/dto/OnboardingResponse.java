package com.placementcopilot.user.dto;

import com.placementcopilot.domain.dto.EnrolledDomainDto;
import java.util.List;

public record OnboardingResponse(
        StudentProfileDto profile,
        List<EnrolledDomainDto> enrolledDomains
) {
}
