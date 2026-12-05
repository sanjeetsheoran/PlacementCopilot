package com.placementcopilot.ai.exception;

import com.placementcopilot.common.exception.ApiException;
import org.springframework.http.HttpStatus;

public class AiProviderException extends ApiException {

    public AiProviderException(HttpStatus status, String errorCode, String message) {
        super(status, errorCode, message);
    }

    public static AiProviderException featureDisabled(String featureKey) {
        return new AiProviderException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "AI_FEATURE_DISABLED",
                "AI feature " + featureKey + " is currently disabled."
        );
    }

    public static AiProviderException serviceUnavailable(String message) {
        return new AiProviderException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "AI_SERVICE_UNAVAILABLE",
                message
        );
    }

    public static AiProviderException upstreamRateLimited(String message) {
        return new AiProviderException(
                HttpStatus.TOO_MANY_REQUESTS,
                "AI_RATE_LIMITED",
                message
        );
    }

    public static AiProviderException invalidResponse(String message) {
        return new AiProviderException(
                HttpStatus.BAD_GATEWAY,
                "AI_INVALID_RESPONSE",
                message
        );
    }
}
