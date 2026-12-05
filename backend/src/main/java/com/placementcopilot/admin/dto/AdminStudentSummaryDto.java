package com.placementcopilot.admin.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AdminStudentSummaryDto(
        UUID userId,
        String fullName,
        String email,
        boolean active,
        boolean emailVerified,
        Instant lastLoginAt,
        Instant createdAt,
        String collegeName,
        String targetRole,
        String experienceLevel,
        BigDecimal overallReadinessPercent,
        int currentStreak,
        int longestStreak,
        int enrolledDomainsCount,
        long applicationsCount
) {}
