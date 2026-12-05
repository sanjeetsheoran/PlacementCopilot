package com.placementcopilot.phase7;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.placementcopilot.analytics.dto.StudentDashboardOverviewDto;
import com.placementcopilot.analytics.service.StudentAnalyticsService;
import com.placementcopilot.ai.repository.AiEvaluationRepository;
import com.placementcopilot.application.entity.JobApplication;
import com.placementcopilot.application.repository.JobApplicationRepository;
import com.placementcopilot.notification.dto.UnreadCountDto;
import com.placementcopilot.notification.entity.Notification;
import com.placementcopilot.notification.entity.NotificationPreference;
import com.placementcopilot.notification.repository.NotificationPreferenceRepository;
import com.placementcopilot.notification.repository.NotificationRepository;
import com.placementcopilot.notification.service.NotificationService;
import com.placementcopilot.productivity.dto.DailyGoalsResponse;
import com.placementcopilot.productivity.dto.StreakSummaryDto;
import com.placementcopilot.productivity.dto.WeeklySummaryDto;
import com.placementcopilot.productivity.service.ProductivityService;
import com.placementcopilot.progress.dto.ReadinessSummaryDto;
import com.placementcopilot.progress.service.ProgressService;
import com.placementcopilot.resume.repository.ResumeAnalysisRepository;
import com.placementcopilot.resume.repository.ResumeRepository;
import com.placementcopilot.roadmap.service.RoadmapService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;

class ApplicationAndNotificationUnitTest {

    @Test
    void notificationRespectsDisabledApplicationPreferences() {
        NotificationRepository notifRepo = mock(NotificationRepository.class);
        NotificationPreferenceRepository prefRepo = mock(NotificationPreferenceRepository.class);
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC);

        NotificationService service = new NotificationService(notifRepo, prefRepo, fixedClock);
        UUID userId = UUID.randomUUID();

        NotificationPreference pref = new NotificationPreference();
        pref.setUserId(userId);
        pref.setInAppEnabled(true);
        pref.setApplicationRemindersEnabled(false);

        when(prefRepo.findByUserId(userId)).thenReturn(Optional.of(pref));

        service.createInAppNotification(
                userId,
                Notification.TYPE_APPLICATION_MILESTONE,
                "Offer received",
                "Congrats",
                "/app/applications"
        );
        verify(notifRepo, never()).saveAndFlush(any());
    }

    @Test
    void analyticsOverviewHandlesEmptyRecordsCleanlyWithoutHardcodedValues() {
        ProgressService progressService = mock(ProgressService.class);
        RoadmapService roadmapService = mock(RoadmapService.class);
        ProductivityService productivityService = mock(ProductivityService.class);
        ResumeRepository resumeRepo = mock(ResumeRepository.class);
        ResumeAnalysisRepository analysisRepo = mock(ResumeAnalysisRepository.class);
        AiEvaluationRepository evalRepo = mock(AiEvaluationRepository.class);
        JobApplicationRepository appRepo = mock(JobApplicationRepository.class);
        NotificationService notifService = mock(NotificationService.class);

        UUID userId = UUID.randomUUID();
        when(progressService.getReadinessSummary(userId)).thenReturn(new ReadinessSummaryDto(
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 0, 0, "Disclaimer", List.of()
        ));
        when(roadmapService.getNextRecommended(userId)).thenReturn(List.of());
        when(productivityService.getStreakSummary(userId)).thenReturn(new StreakSummaryDto(
                0, 0, false, 0, 0, LocalDate.of(2026, 12, 2), "Asia/Kolkata"
        ));
        when(productivityService.getWeeklySummary(userId)).thenReturn(new WeeklySummaryDto(
                LocalDate.of(2026, 11, 26), LocalDate.of(2026, 12, 2), "Asia/Kolkata", 0, 0, BigDecimal.ZERO, 0, List.of()
        ));
        when(productivityService.getGoalsForDate(userId, null)).thenReturn(new DailyGoalsResponse(
                LocalDate.of(2026, 12, 2), "Asia/Kolkata", List.of(), List.of()
        ));
        when(resumeRepo.findByUserIdOrderByPrimaryDescCreatedAtDesc(userId)).thenReturn(List.of());
        when(evalRepo.findByUserIdWithTopicOrderByCreatedAtDesc(any(), any())).thenReturn(Page.empty());
        when(appRepo.findAllByUserIdWithRelations(userId)).thenReturn(List.of());
        when(notifService.getUnreadCount(userId)).thenReturn(new UnreadCountDto(0));

        StudentAnalyticsService analytics = new StudentAnalyticsService(
                progressService, roadmapService, productivityService,
                resumeRepo, analysisRepo, evalRepo, appRepo, notifService
        );

        StudentDashboardOverviewDto overview = analytics.getStudentOverview(userId);
        assertThat(overview.totalApplications()).isZero();
        assertThat(overview.applicationFunnel()).containsKeys(JobApplication.ALL_STAGES.toArray(String[]::new));
        assertThat(overview.applicationFunnel().values()).allMatch(v -> v == 0L);
        assertThat(overview.latestAtsScore()).isNull();
        assertThat(overview.averageEvaluationScore()).isNull();
        assertThat(overview.weeklyStudyMinutes()).isZero();
    }
}
