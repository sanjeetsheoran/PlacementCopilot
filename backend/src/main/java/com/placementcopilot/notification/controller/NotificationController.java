package com.placementcopilot.notification.controller;

import com.placementcopilot.common.security.SecurityUtils;
import com.placementcopilot.notification.dto.NotificationDto;
import com.placementcopilot.notification.dto.NotificationFeedResponse;
import com.placementcopilot.notification.dto.NotificationPreferencesDto;
import com.placementcopilot.notification.dto.UnreadCountDto;
import com.placementcopilot.notification.dto.UpdateNotificationPreferencesRequest;
import com.placementcopilot.notification.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
@PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
@Tag(name = "Notifications", description = "In-app notifications feed, unread badge count, and user notification preferences")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @Operation(summary = "List paginated notifications and unread count")
    public ResponseEntity<NotificationFeedResponse> listNotifications(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                notificationService.listNotifications(SecurityUtils.getCurrentUserId(), unreadOnly, page, size)
        );
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Get current unread notification count")
    public ResponseEntity<UnreadCountDto> getUnreadCount() {
        return ResponseEntity.ok(
                notificationService.getUnreadCount(SecurityUtils.getCurrentUserId())
        );
    }

    @PatchMapping("/{notificationId}/read")
    @Operation(summary = "Mark a single notification as read")
    public ResponseEntity<NotificationDto> markRead(@PathVariable UUID notificationId) {
        return ResponseEntity.ok(
                notificationService.markRead(SecurityUtils.getCurrentUserId(), notificationId)
        );
    }

    @RequestMapping(value = "/read-all", method = {RequestMethod.PATCH, RequestMethod.POST})
    @Operation(summary = "Mark all notifications as read for current user")
    public ResponseEntity<Void> markAllRead() {
        notificationService.markAllRead(SecurityUtils.getCurrentUserId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/preferences")
    @Operation(summary = "Get current user notification preferences")
    public ResponseEntity<NotificationPreferencesDto> getPreferences() {
        return ResponseEntity.ok(
                notificationService.getPreferences(SecurityUtils.getCurrentUserId())
        );
    }

    @RequestMapping(value = "/preferences", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @Operation(summary = "Update user notification preferences")
    public ResponseEntity<NotificationPreferencesDto> updatePreferences(
            @Valid @RequestBody UpdateNotificationPreferencesRequest request
    ) {
        return ResponseEntity.ok(
                notificationService.updatePreferences(SecurityUtils.getCurrentUserId(), request)
        );
    }
}
