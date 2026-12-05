package com.placementcopilot.admin.dto;

import com.placementcopilot.progress.dto.TrackReadinessDto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record AdminStudentDetailDto(
        UUID userId,
        String fullName,
        String email,
        boolean active,
        boolean emailVerified,
        Instant lastLoginAt,
        Instant createdAt,
        String collegeName,
        String degree,
        Integer graduationYear,
        String targetRole,
        String experienceLevel,
        Integer dailyStudyMinutesTarget,
        String timezone,
        BigDecimal overallReadinessPercent,
        List<TrackReadinessDto> tracks,
        int currentStreak,
        int longestStreak,
        int weeklyStudyMinutes,
        long totalResumes,
        Map<String, Long> applicationFunnel
) {}
