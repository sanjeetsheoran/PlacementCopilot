package com.placementcopilot.user.dto;

import java.time.Instant;
import java.util.UUID;

public record StudentProfileDto(
        UUID id,
        UUID userId,
        String fullName,
        String email,
        boolean emailVerified,
        String collegeName,
        String degree,
        Integer graduationYear,
        String targetRole,
        String experienceLevel,
        Integer dailyStudyMinutesTarget,
        String timezone,
        String githubUrl,
        String linkedinUrl,
        String bio,
        boolean onboardingCompleted,
        Instant updatedAt
) {
}
