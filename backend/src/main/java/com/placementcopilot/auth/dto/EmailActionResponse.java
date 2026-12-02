package com.placementcopilot.auth.dto;

public record EmailActionResponse(
        String message,
        boolean deliveredViaExternalProvider,
        String deliveryMode,
        String devPreviewUrl
) {
}
