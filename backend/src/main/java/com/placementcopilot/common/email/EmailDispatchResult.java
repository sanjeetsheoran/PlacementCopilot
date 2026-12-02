package com.placementcopilot.common.email;

public record EmailDispatchResult(
        boolean deliveredViaExternalProvider,
        String deliveryMode,
        String devPreviewUrl
) {
}
