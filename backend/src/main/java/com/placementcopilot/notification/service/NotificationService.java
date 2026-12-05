package com.placementcopilot.notification.service;

import com.placementcopilot.common.dto.PageResponse;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.notification.dto.NotificationDto;
import com.placementcopilot.notification.dto.NotificationFeedResponse;
import com.placementcopilot.notification.dto.NotificationPreferencesDto;
import com.placementcopilot.notification.dto.UnreadCountDto;
import com.placementcopilot.notification.dto.UpdateNotificationPreferencesRequest;
import com.placementcopilot.notification.entity.Notification;
import com.placementcopilot.notification.entity.NotificationPreference;
import com.placementcopilot.notification.repository.NotificationPreferenceRepository;
import com.placementcopilot.notification.repository.NotificationRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationPreferenceRepository preferenceRepository;
    private final Clock clock;

    public NotificationService(
            NotificationRepository notificationRepository,
            NotificationPreferenceRepository preferenceRepository,
            Clock systemClock
    ) {
        this.notificationRepository = notificationRepository;
        this.preferenceRepository = preferenceRepository;
        this.clock = systemClock;
    }

    @Transactional(readOnly = true)
    public NotificationFeedResponse listNotifications(UUID userId, boolean unreadOnly, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageable = PageRequest.of(safePage, safeSize);

        Page<Notification> rows = unreadOnly
                ? notificationRepository.findByUserIdAndReadFalseOrderByCreatedAtDesc(userId, pageable)
                : notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);

        long unreadCount = notificationRepository.countByUserIdAndReadFalse(userId);
        return new NotificationFeedResponse(unreadCount, PageResponse.from(rows.map(this::toDto)));
    }

    @Transactional(readOnly = true)
    public UnreadCountDto getUnreadCount(UUID userId) {
        return new UnreadCountDto(notificationRepository.countByUserIdAndReadFalse(userId));
    }

    @Transactional
    public NotificationDto markRead(UUID userId, UUID notificationId) {
        Notification entity = notificationRepository.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (!entity.isRead()) {
            entity.setRead(true);
            entity.setReadAt(Instant.now(clock));
            entity = notificationRepository.saveAndFlush(entity);
        }
        return toDto(entity);
    }

    @Transactional
    public void markAllRead(UUID userId) {
        notificationRepository.markAllReadForUser(userId, Instant.now(clock));
    }

    @Transactional
    public NotificationPreferencesDto getPreferences(UUID userId) {
        return toPreferencesDto(getOrCreatePreferenceEntity(userId));
    }

    @Transactional
    public NotificationPreferencesDto updatePreferences(UUID userId, UpdateNotificationPreferencesRequest req) {
        NotificationPreference pref = getOrCreatePreferenceEntity(userId);
        pref.setInAppEnabled(req.inAppEnabled());
        pref.setStreakRemindersEnabled(req.streakRemindersEnabled());
        pref.setMilestoneAlertsEnabled(req.milestoneAlertsEnabled());
        pref.setApplicationRemindersEnabled(req.applicationRemindersEnabled());
        pref.setSyllabusUpdatesEnabled(req.syllabusUpdatesEnabled());
        pref = preferenceRepository.saveAndFlush(pref);
        return toPreferencesDto(pref);
    }

    @Transactional
    public void createInAppNotification(
            UUID userId,
            String type,
            String title,
            String message,
            String actionUrl
    ) {
        NotificationPreference pref = getOrCreatePreferenceEntity(userId);
        if (!isCategoryEnabled(pref, type)) {
            return;
        }
        Notification entity = new Notification();
        entity.setUserId(userId);
        entity.setType(type);
        entity.setTitle(title);
        entity.setMessage(message);
        entity.setActionUrl(actionUrl);
        entity.setRead(false);
        notificationRepository.saveAndFlush(entity);
    }

    private NotificationPreference getOrCreatePreferenceEntity(UUID userId) {
        return preferenceRepository.findByUserId(userId)
                .orElseGet(() -> {
                    NotificationPreference created = new NotificationPreference();
                    created.setUserId(userId);
                    return preferenceRepository.saveAndFlush(created);
                });
    }

    private boolean isCategoryEnabled(NotificationPreference pref, String type) {
        if (!pref.isInAppEnabled()) {
            return false;
        }
        return switch (type) {
            case Notification.TYPE_STREAK_RISK -> pref.isStreakRemindersEnabled();
            case Notification.TYPE_TOPIC_UNLOCKED, Notification.TYPE_MILESTONE -> pref.isMilestoneAlertsEnabled();
            case Notification.TYPE_INTERVIEW_REMINDER, Notification.TYPE_APPLICATION_MILESTONE ->
                    pref.isApplicationRemindersEnabled();
            case Notification.TYPE_SYLLABUS_UPDATE -> pref.isSyllabusUpdatesEnabled();
            default -> true;
        };
    }

    private NotificationDto toDto(Notification n) {
        return new NotificationDto(
                n.getId(),
                n.getType(),
                n.getTitle(),
                n.getMessage(),
                n.getActionUrl(),
                n.isRead(),
                n.getReadAt(),
                n.getCreatedAt()
        );
    }

    private NotificationPreferencesDto toPreferencesDto(NotificationPreference p) {
        return new NotificationPreferencesDto(
                p.isInAppEnabled(),
                p.isStreakRemindersEnabled(),
                p.isMilestoneAlertsEnabled(),
                p.isApplicationRemindersEnabled(),
                p.isSyllabusUpdatesEnabled()
        );
    }
}
