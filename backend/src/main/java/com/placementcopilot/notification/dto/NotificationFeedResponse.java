package com.placementcopilot.notification.dto;

import com.placementcopilot.common.dto.PageResponse;

public record NotificationFeedResponse(
        long unreadCount,
        PageResponse<NotificationDto> page
) {
}
