package com.placementcopilot.auth.dto;

import com.placementcopilot.common.email.EmailDispatchResult;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        UserSummaryDto user,
        EmailDispatchResult emailVerificationDispatch
) {
}
