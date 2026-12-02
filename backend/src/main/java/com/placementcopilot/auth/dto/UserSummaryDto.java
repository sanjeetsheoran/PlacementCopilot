package com.placementcopilot.auth.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record UserSummaryDto(
        UUID id,
        String email,
        String fullName,
        List<String> roles,
        boolean active,
        boolean emailVerified,
        Instant lastLoginAt,
        Instant createdAt
) {
}
