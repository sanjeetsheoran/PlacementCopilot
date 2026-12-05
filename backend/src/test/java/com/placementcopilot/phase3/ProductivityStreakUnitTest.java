package com.placementcopilot.phase3;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.placementcopilot.domain.service.DomainCatalogService;
import com.placementcopilot.productivity.dto.DailyGoalsResponse;
import com.placementcopilot.productivity.dto.LogManualSessionRequest;
import com.placementcopilot.productivity.dto.StreakSummaryDto;
import com.placementcopilot.productivity.dto.StudySessionDto;
import com.placementcopilot.productivity.entity.DailyGoal;
import com.placementcopilot.productivity.entity.StreakHistory;
import com.placementcopilot.productivity.entity.StudySession;
import com.placementcopilot.productivity.repository.DailyGoalRepository;
import com.placementcopilot.productivity.repository.StreakHistoryRepository;
import com.placementcopilot.productivity.repository.StudySessionRepository;
import com.placementcopilot.productivity.service.ProductivityService;
import com.placementcopilot.roadmap.service.RoadmapService;
import com.placementcopilot.user.dto.StudentProfileDto;
import com.placementcopilot.user.service.StudentProfileService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductivityStreakUnitTest {

    @Mock private DailyGoalRepository goalRepository;
    @Mock private StudySessionRepository sessionRepository;
    @Mock private StreakHistoryRepository streakRepository;
    @Mock private StudentProfileService studentProfileService;
    @Mock private DomainCatalogService domainCatalogService;
    @Mock private RoadmapService roadmapService;

    private StudentProfileDto profileWithTimezone(UUID userId, String timezone) {
        return new StudentProfileDto(
                UUID.randomUUID(),
                userId,
                "Test Student",
                "test@example.com",
                true,
                null,
                null,
                null,
                null,
                "FRESHER",
                120,
                timezone,
                null,
                null,
                null,
                false,
                Instant.now()
        );
    }

    @Test
    void streakShouldAggregateSameDayIncrementConsecutiveAndResetAfterGap() {
        UUID userId = UUID.randomUUID();
        // Fixed instant: 2026-12-05T10:00:00Z (2026-12-05 15:30 IST)
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-05T10:00:00Z"), ZoneOffset.UTC);
        ProductivityService service = new ProductivityService(
                goalRepository,
                sessionRepository,
                streakRepository,
                studentProfileService,
                domainCatalogService,
                roadmapService,
                fixedClock
        );

        Map<LocalDate, StreakHistory> historyStore = new HashMap<>();
        Map<LocalDate, Long> minutesByDate = new HashMap<>();
        Map<LocalDate, Long> goalsByDate = new HashMap<>();

        when(studentProfileService.getCurrentProfile(userId))
                .thenReturn(profileWithTimezone(userId, "Asia/Kolkata"));
        when(sessionRepository.saveAndFlush(any(StudySession.class))).thenAnswer(inv -> {
            StudySession s = inv.getArgument(0);
            if (s.getId() == null) s.setId(UUID.randomUUID());
            minutesByDate.merge(s.getSessionDate(), (long) s.getDurationMinutes(), Long::sum);
            return s;
        });
        when(sessionRepository.findByIdAndUserIdWithRelations(any(), eq(userId))).thenReturn(Optional.empty());
        when(sessionRepository.sumCompletedMinutesByUserIdAndDate(eq(userId), any())).thenAnswer(inv -> {
            LocalDate d = inv.getArgument(1);
            return minutesByDate.getOrDefault(d, 0L);
        });
        when(goalRepository.countByUserIdAndGoalDateAndCompletedTrue(eq(userId), any())).thenAnswer(inv -> {
            LocalDate d = inv.getArgument(1);
            return goalsByDate.getOrDefault(d, 0L);
        });
        when(streakRepository.findByUserIdAndActivityDate(eq(userId), any())).thenAnswer(inv -> {
            LocalDate d = inv.getArgument(1);
            return Optional.ofNullable(historyStore.get(d));
        });
        when(streakRepository.saveAndFlush(any(StreakHistory.class))).thenAnswer(inv -> {
            StreakHistory sh = inv.getArgument(0);
            historyStore.put(sh.getActivityDate(), sh);
            return sh;
        });
        when(streakRepository.findByUserIdOrderByActivityDateAsc(userId)).thenAnswer(inv -> {
            List<StreakHistory> sorted = new ArrayList<>(historyStore.values());
            sorted.sort(Comparator.comparing(StreakHistory::getActivityDate));
            return sorted;
        });
        when(streakRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        // Day 1..3 consecutive: Dec 1, Dec 2, Dec 3 -> streak 3
        service.logManualSession(userId, new LogManualSessionRequest(LocalDate.of(2026, 12, 1), 30, null, null, null, "Day 1"));
        service.logManualSession(userId, new LogManualSessionRequest(LocalDate.of(2026, 12, 2), 45, null, null, null, "Day 2"));
        service.logManualSession(userId, new LogManualSessionRequest(LocalDate.of(2026, 12, 3), 25, null, null, null, "Day 3"));

        // Dec 4 is MISSED (gap)!
        // Dec 5 has TWO separate sessions on the same day -> streak resets to 1 (NOT 2, NOT 4!)
        service.logManualSession(userId, new LogManualSessionRequest(LocalDate.of(2026, 12, 5), 20, null, null, null, "Morning"));
        service.logManualSession(userId, new LogManualSessionRequest(LocalDate.of(2026, 12, 5), 40, null, null, null, "Evening"));

        StreakSummaryDto summary = service.getStreakSummary(userId);
        assertThat(summary.studiedToday()).isTrue();
        assertThat(summary.todayMinutes()).isEqualTo(60);
        assertThat(summary.currentStreak()).isEqualTo(1);
        assertThat(summary.longestStreak()).isEqualTo(3);
        assertThat(historyStore.get(LocalDate.of(2026, 12, 3)).getStreakCount()).isEqualTo(3);
        assertThat(historyStore.get(LocalDate.of(2026, 12, 5)).getStreakCount()).isEqualTo(1);
    }

    @Test
    void timezoneRolloverShouldResolveDifferentLocalDatesForKolkataAndNewYorkAtSameInstant() {
        // 2026-12-01T20:00:00Z ->
        //   Asia/Kolkata (UTC+5:30) = 2026-12-02 01:30
        //   America/New_York (UTC-5) = 2026-12-01 15:00
        Clock midnightBoundaryClock = Clock.fixed(Instant.parse("2026-12-01T20:00:00Z"), ZoneOffset.UTC);
        ProductivityService service = new ProductivityService(
                goalRepository,
                sessionRepository,
                streakRepository,
                studentProfileService,
                domainCatalogService,
                roadmapService,
                midnightBoundaryClock
        );

        UUID istUser = UUID.randomUUID();
        UUID estUser = UUID.randomUUID();

        when(studentProfileService.getCurrentProfile(istUser))
                .thenReturn(profileWithTimezone(istUser, "Asia/Kolkata"));
        when(studentProfileService.getCurrentProfile(estUser))
                .thenReturn(profileWithTimezone(estUser, "America/New_York"));
        when(roadmapService.getNextRecommended(any())).thenReturn(List.of());
        when(goalRepository.findByUserIdAndGoalDateWithRelations(any(), any())).thenReturn(List.of());
        when(goalRepository.save(any(DailyGoal.class))).thenAnswer(inv -> inv.getArgument(0));
        when(sessionRepository.findFirstByUserIdAndStatusWithRelations(any(), any())).thenReturn(Optional.empty());
        when(sessionRepository.saveAndFlush(any(StudySession.class))).thenAnswer(inv -> {
            StudySession s = inv.getArgument(0);
            s.setId(UUID.randomUUID());
            return s;
        });

        DailyGoalsResponse istGoals = service.getGoalsForDate(istUser, null);
        DailyGoalsResponse estGoals = service.getGoalsForDate(estUser, null);

        assertThat(istGoals.date()).isEqualTo(LocalDate.of(2026, 12, 2));
        assertThat(estGoals.date()).isEqualTo(LocalDate.of(2026, 12, 1));

        StudySessionDto istTimer = service.startTimer(istUser, null);
        StudySessionDto estTimer = service.startTimer(estUser, null);

        assertThat(istTimer.sessionDate()).isEqualTo(LocalDate.of(2026, 12, 2));
        assertThat(estTimer.sessionDate()).isEqualTo(LocalDate.of(2026, 12, 1));
    }
}
