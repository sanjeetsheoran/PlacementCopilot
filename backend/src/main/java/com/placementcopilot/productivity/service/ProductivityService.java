package com.placementcopilot.productivity.service;

import com.placementcopilot.common.dto.PageResponse;
import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.common.exception.ConflictException;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.domain.entity.Domain;
import com.placementcopilot.domain.entity.Subtopic;
import com.placementcopilot.domain.entity.Topic;
import com.placementcopilot.domain.service.DomainCatalogService;
import com.placementcopilot.productivity.dto.CreateCustomGoalRequest;
import com.placementcopilot.productivity.dto.DailyGoalDto;
import com.placementcopilot.productivity.dto.DailyGoalsResponse;
import com.placementcopilot.productivity.dto.HeatmapDayDto;
import com.placementcopilot.productivity.dto.LogManualSessionRequest;
import com.placementcopilot.productivity.dto.StartTimerRequest;
import com.placementcopilot.productivity.dto.StopTimerRequest;
import com.placementcopilot.productivity.dto.StreakSummaryDto;
import com.placementcopilot.productivity.dto.StudySessionDto;
import com.placementcopilot.productivity.dto.UpdateDailyGoalRequest;
import com.placementcopilot.productivity.dto.WeeklySummaryDto;
import com.placementcopilot.productivity.entity.DailyGoal;
import com.placementcopilot.productivity.entity.StreakHistory;
import com.placementcopilot.productivity.entity.StudySession;
import com.placementcopilot.productivity.repository.DailyGoalRepository;
import com.placementcopilot.productivity.repository.StreakHistoryRepository;
import com.placementcopilot.productivity.repository.StudySessionRepository;
import com.placementcopilot.roadmap.dto.RecommendedTopicDto;
import com.placementcopilot.roadmap.service.RoadmapService;
import com.placementcopilot.user.service.StudentProfileService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ProductivityService {

    private static final String DEFAULT_TIMEZONE = "Asia/Kolkata";
    private static final List<String> DEFAULT_CORE_TITLES = List.of(
            "Complete 1 core roadmap module",
            "Practice problem solving & coding drills",
            "Review revision notes & key concepts"
    );

    private final DailyGoalRepository goalRepository;
    private final StudySessionRepository sessionRepository;
    private final StreakHistoryRepository streakRepository;
    private final StudentProfileService studentProfileService;
    private final DomainCatalogService domainCatalogService;
    private final RoadmapService roadmapService;
    private final Clock clock;

    public ProductivityService(
            DailyGoalRepository goalRepository,
            StudySessionRepository sessionRepository,
            StreakHistoryRepository streakRepository,
            StudentProfileService studentProfileService,
            DomainCatalogService domainCatalogService,
            RoadmapService roadmapService,
            Clock systemClock
    ) {
        this.goalRepository = goalRepository;
        this.sessionRepository = sessionRepository;
        this.streakRepository = streakRepository;
        this.studentProfileService = studentProfileService;
        this.domainCatalogService = domainCatalogService;
        this.roadmapService = roadmapService;
        this.clock = systemClock;
    }

    // ==================== Daily Goals ====================

    @Transactional
    public DailyGoalsResponse getGoalsForDate(UUID userId, LocalDate requestedDate) {
        ZoneId zoneId = resolveUserZoneId(userId);
        LocalDate targetDate = requestedDate != null ? requestedDate : LocalDate.now(clock.withZone(zoneId));

        List<DailyGoal> existing = goalRepository.findByUserIdAndGoalDateWithRelations(userId, targetDate);
        Set<Integer> existingCoreSlots = existing.stream()
                .filter(g -> DailyGoal.TYPE_CORE.equals(g.getSlotType()) && g.getSlotNumber() != null)
                .map(DailyGoal::getSlotNumber)
                .collect(Collectors.toSet());

        if (existingCoreSlots.size() < 3) {
            List<RecommendedTopicDto> recommended = safeRecommendedTopics(userId);
            for (int slot = 1; slot <= 3; slot++) {
                if (!existingCoreSlots.contains(slot)) {
                    DailyGoal core = new DailyGoal();
                    core.setUserId(userId);
                    core.setGoalDate(targetDate);
                    core.setSlotType(DailyGoal.TYPE_CORE);
                    core.setSlotNumber(slot);
                    core.setCompleted(false);

                    int recIndex = slot - 1;
                    if (recIndex < recommended.size()) {
                        RecommendedTopicDto rec = recommended.get(recIndex);
                        core.setTitle("Study " + rec.title());
                        core.setDomain(safeActiveDomain(rec.primaryDomainId()));
                        core.setTopic(safeActiveTopic(rec.topicId()));
                        core.setTargetMinutes(45);
                    } else {
                        core.setTitle(DEFAULT_CORE_TITLES.get(recIndex));
                        core.setTargetMinutes(30);
                    }
                    goalRepository.save(core);
                }
            }
            goalRepository.flush();
            existing = goalRepository.findByUserIdAndGoalDateWithRelations(userId, targetDate);
        }

        List<DailyGoalDto> coreGoals = existing.stream()
                .filter(g -> DailyGoal.TYPE_CORE.equals(g.getSlotType()))
                .map(this::toGoalDto)
                .toList();
        List<DailyGoalDto> customGoals = existing.stream()
                .filter(g -> DailyGoal.TYPE_CUSTOM.equals(g.getSlotType()))
                .map(this::toGoalDto)
                .toList();

        return new DailyGoalsResponse(targetDate, zoneId.getId(), coreGoals, customGoals);
    }

    @Transactional
    public DailyGoalDto createCustomGoal(UUID userId, CreateCustomGoalRequest req) {
        ZoneId zoneId = resolveUserZoneId(userId);
        LocalDate targetDate = req.goalDate() != null ? req.goalDate() : LocalDate.now(clock.withZone(zoneId));

        Domain domain = req.domainId() != null ? domainCatalogService.getActiveDomainOrThrow(req.domainId()) : null;
        Topic topic = req.topicId() != null ? domainCatalogService.getActiveTopicOrThrow(req.topicId()) : null;

        DailyGoal goal = new DailyGoal();
        goal.setUserId(userId);
        goal.setGoalDate(targetDate);
        goal.setSlotType(DailyGoal.TYPE_CUSTOM);
        goal.setSlotNumber(null);
        goal.setTitle(req.title().trim());
        goal.setDomain(domain);
        goal.setTopic(topic);
        goal.setTargetMinutes(req.targetMinutes());
        goal.setCompleted(false);
        goal = goalRepository.saveAndFlush(goal);

        DailyGoal reloaded = goalRepository.findByIdAndUserIdWithRelations(goal.getId(), userId).orElse(goal);
        return toGoalDto(reloaded);
    }

    @Transactional
    public DailyGoalDto updateGoal(UUID userId, UUID goalId, UpdateDailyGoalRequest req) {
        DailyGoal goal = goalRepository.findByIdAndUserIdWithRelations(goalId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Daily goal not found"));

        if (req.title() != null) {
            if (!StringUtils.hasText(req.title())) {
                throw new BadRequestException("VALIDATION_ERROR", "Goal title cannot be blank");
            }
            goal.setTitle(req.title().trim());
        }
        if (Boolean.TRUE.equals(req.clearTopicLink())) {
            goal.setDomain(null);
            goal.setTopic(null);
        } else {
            if (req.domainId() != null) {
                goal.setDomain(domainCatalogService.getActiveDomainOrThrow(req.domainId()));
            }
            if (req.topicId() != null) {
                goal.setTopic(domainCatalogService.getActiveTopicOrThrow(req.topicId()));
            }
        }
        if (req.targetMinutes() != null) {
            goal.setTargetMinutes(req.targetMinutes());
        }

        boolean completionChanged = false;
        if (req.completed() != null && req.completed() != goal.isCompleted()) {
            completionChanged = true;
            goal.setCompleted(req.completed());
            goal.setCompletedAt(req.completed() ? Instant.now(clock) : null);
        }

        goal = goalRepository.saveAndFlush(goal);
        if (completionChanged) {
            recalculateStreakForDate(userId, goal.getGoalDate());
        }
        return toGoalDto(goal);
    }

    @Transactional
    public void deleteCustomGoal(UUID userId, UUID goalId) {
        DailyGoal goal = goalRepository.findByIdAndUserId(goalId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Daily goal not found"));

        if (DailyGoal.TYPE_CORE.equals(goal.getSlotType())) {
            throw new BadRequestException("CORE_GOAL_CANNOT_BE_DELETED", "Core daily goal slots cannot be deleted");
        }

        LocalDate goalDate = goal.getGoalDate();
        boolean wasCompleted = goal.isCompleted();
        goalRepository.delete(goal);
        goalRepository.flush();

        if (wasCompleted) {
            recalculateStreakForDate(userId, goalDate);
        }
    }

    // ==================== Study Sessions & Live Timer ====================

    @Transactional
    public StudySessionDto startTimer(UUID userId, StartTimerRequest req) {
        Optional<StudySession> existingActive = sessionRepository.findFirstByUserIdAndStatusWithRelations(
                userId,
                StudySession.STATUS_ACTIVE
        );
        if (existingActive.isPresent()) {
            throw new ConflictException("ACTIVE_TIMER_EXISTS", "An active study timer is already running");
        }

        ZoneId zoneId = resolveUserZoneId(userId);
        Instant now = Instant.now(clock);
        LocalDate sessionDate = LocalDate.ofInstant(now, zoneId);

        Domain domain = req != null && req.domainId() != null
                ? domainCatalogService.getActiveDomainOrThrow(req.domainId())
                : null;
        Subtopic subtopic = req != null && req.subtopicId() != null
                ? domainCatalogService.getActiveSubtopicOrThrow(req.subtopicId())
                : null;
        Topic topic = req != null && req.topicId() != null
                ? domainCatalogService.getActiveTopicOrThrow(req.topicId())
                : (subtopic != null ? subtopic.getTopic() : null);

        StudySession session = new StudySession();
        session.setUserId(userId);
        session.setDomain(domain);
        session.setTopic(topic);
        session.setSubtopic(subtopic);
        session.setSessionDate(sessionDate);
        session.setMode(StudySession.MODE_TIMER);
        session.setStatus(StudySession.STATUS_ACTIVE);
        session.setStartedAt(now);
        session.setEndedAt(null);
        session.setDurationMinutes(0);
        session.setNotes(req != null && StringUtils.hasText(req.notes()) ? req.notes().trim() : null);
        session = sessionRepository.saveAndFlush(session);

        StudySession reloaded = sessionRepository.findByIdAndUserIdWithRelations(session.getId(), userId).orElse(session);
        return toSessionDto(reloaded);
    }

    @Transactional(readOnly = true)
    public Optional<StudySessionDto> getActiveTimer(UUID userId) {
        return sessionRepository
                .findFirstByUserIdAndStatusWithRelations(userId, StudySession.STATUS_ACTIVE)
                .map(this::toSessionDto);
    }

    @Transactional
    public StudySessionDto stopActiveTimer(UUID userId, StopTimerRequest req) {
        StudySession active = sessionRepository
                .findFirstByUserIdAndStatusWithRelations(userId, StudySession.STATUS_ACTIVE)
                .orElseThrow(() -> new ConflictException("NO_ACTIVE_TIMER", "No active study timer is running"));
        return finalizeTimerSession(userId, active, req);
    }

    @Transactional
    public StudySessionDto stopTimerById(UUID userId, UUID sessionId, StopTimerRequest req) {
        StudySession session = sessionRepository.findByIdAndUserIdWithRelations(sessionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Study session not found"));
        if (!StudySession.STATUS_ACTIVE.equals(session.getStatus())) {
            throw new ConflictException("TIMER_ALREADY_STOPPED", "This study session is already completed");
        }
        return finalizeTimerSession(userId, session, req);
    }

    @Transactional
    public StudySessionDto logManualSession(UUID userId, LogManualSessionRequest req) {
        ZoneId zoneId = resolveUserZoneId(userId);
        Instant now = Instant.now(clock);
        LocalDate today = LocalDate.ofInstant(now, zoneId);
        LocalDate sessionDate = req.sessionDate() != null ? req.sessionDate() : today;

        if (sessionDate.isAfter(today)) {
            throw new BadRequestException("FUTURE_SESSION_DATE", "Cannot log study sessions for a future date");
        }

        Domain domain = req.domainId() != null ? domainCatalogService.getActiveDomainOrThrow(req.domainId()) : null;
        Subtopic subtopic = req.subtopicId() != null ? domainCatalogService.getActiveSubtopicOrThrow(req.subtopicId()) : null;
        Topic topic = req.topicId() != null
                ? domainCatalogService.getActiveTopicOrThrow(req.topicId())
                : (subtopic != null ? subtopic.getTopic() : null);

        Instant endedAt = sessionDate.equals(today)
                ? now
                : sessionDate.atTime(18, 0).atZone(zoneId).toInstant();
        Instant startedAt = endedAt.minusSeconds((long) req.durationMinutes() * 60L);

        StudySession session = new StudySession();
        session.setUserId(userId);
        session.setDomain(domain);
        session.setTopic(topic);
        session.setSubtopic(subtopic);
        session.setSessionDate(sessionDate);
        session.setMode(StudySession.MODE_MANUAL);
        session.setStatus(StudySession.STATUS_COMPLETED);
        session.setStartedAt(startedAt);
        session.setEndedAt(endedAt);
        session.setDurationMinutes(req.durationMinutes());
        session.setNotes(StringUtils.hasText(req.notes()) ? req.notes().trim() : null);
        session = sessionRepository.saveAndFlush(session);

        recalculateStreakForDate(userId, sessionDate);
        StudySession reloaded = sessionRepository.findByIdAndUserIdWithRelations(session.getId(), userId).orElse(session);
        return toSessionDto(reloaded);
    }

    @Transactional(readOnly = true)
    public PageResponse<StudySessionDto> listSessions(
            UUID userId,
            LocalDate from,
            LocalDate to,
            int page,
            int size
    ) {
        LocalDate safeFrom = from != null ? from : LocalDate.of(2000, 1, 1);
        LocalDate safeTo = to != null ? to : LocalDate.of(2100, 12, 31);
        if (safeFrom.isAfter(safeTo)) {
            throw new BadRequestException("INVALID_DATE_RANGE", "from date must not be after to date");
        }
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        return PageResponse.from(
                sessionRepository.findByUserIdAndDateRange(userId, safeFrom, safeTo, PageRequest.of(safePage, safeSize))
                        .map(this::toSessionDto)
        );
    }

    // ==================== Streak & Analytics ====================

    @Transactional(readOnly = true)
    public StreakSummaryDto getStreakSummary(UUID userId) {
        ZoneId zoneId = resolveUserZoneId(userId);
        LocalDate today = LocalDate.now(clock.withZone(zoneId));
        LocalDate yesterday = today.minusDays(1);

        List<StreakHistory> rows = streakRepository.findByUserIdOrderByActivityDateAsc(userId);
        Map<LocalDate, StreakHistory> byDate = new HashMap<>();
        int longestStreak = 0;
        for (StreakHistory row : rows) {
            byDate.put(row.getActivityDate(), row);
            if (row.getStreakCount() > longestStreak) {
                longestStreak = row.getStreakCount();
            }
        }

        StreakHistory todayRow = byDate.get(today);
        StreakHistory yesterdayRow = byDate.get(yesterday);
        boolean studiedToday = todayRow != null && todayRow.isStreakQualified();
        int todayMinutes = todayRow != null ? todayRow.getMinutesStudied() : 0;
        int todayGoalsCompleted = todayRow != null ? todayRow.getGoalsCompleted() : 0;

        int currentStreak = 0;
        if (studiedToday) {
            currentStreak = todayRow.getStreakCount();
        } else if (yesterdayRow != null && yesterdayRow.isStreakQualified()) {
            currentStreak = yesterdayRow.getStreakCount();
        }

        return new StreakSummaryDto(
                currentStreak,
                longestStreak,
                studiedToday,
                todayMinutes,
                todayGoalsCompleted,
                today,
                zoneId.getId()
        );
    }

    @Transactional(readOnly = true)
    public List<HeatmapDayDto> getHeatmap(UUID userId, int days) {
        if (days < 7 || days > 365) {
            throw new BadRequestException("INVALID_HEATMAP_DAYS", "days must be between 7 and 365");
        }
        ZoneId zoneId = resolveUserZoneId(userId);
        LocalDate today = LocalDate.now(clock.withZone(zoneId));
        LocalDate startDate = today.minusDays(days - 1L);

        Map<LocalDate, StreakHistory> byDate = streakRepository
                .findByUserIdAndActivityDateBetweenOrderByActivityDateAsc(userId, startDate, today)
                .stream()
                .collect(Collectors.toMap(StreakHistory::getActivityDate, row -> row));

        List<HeatmapDayDto> result = new ArrayList<>(days);
        for (int i = 0; i < days; i++) {
            LocalDate date = startDate.plusDays(i);
            StreakHistory row = byDate.get(date);
            int mins = row != null ? row.getMinutesStudied() : 0;
            int goals = row != null ? row.getGoalsCompleted() : 0;
            int streakCount = row != null ? row.getStreakCount() : 0;
            result.add(new HeatmapDayDto(date, mins, goals, streakCount, computeIntensityLevel(mins, goals)));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public WeeklySummaryDto getWeeklySummary(UUID userId) {
        ZoneId zoneId = resolveUserZoneId(userId);
        LocalDate today = LocalDate.now(clock.withZone(zoneId));
        LocalDate startDate = today.minusDays(6);
        List<HeatmapDayDto> days = getHeatmap(userId, 7);

        int totalMinutes = 0;
        int totalGoalsCompleted = 0;
        int activeDaysCount = 0;
        for (HeatmapDayDto d : days) {
            totalMinutes += d.minutesStudied();
            totalGoalsCompleted += d.goalsCompleted();
            if (d.minutesStudied() > 0 || d.goalsCompleted() > 0) {
                activeDaysCount++;
            }
        }
        BigDecimal dailyAvg = BigDecimal.valueOf(totalMinutes)
                .divide(BigDecimal.valueOf(7), 1, RoundingMode.HALF_UP);

        return new WeeklySummaryDto(
                startDate,
                today,
                zoneId.getId(),
                totalMinutes,
                totalGoalsCompleted,
                dailyAvg,
                activeDaysCount,
                days
        );
    }

    // ==================== Internal Helpers ====================

    private StudySessionDto finalizeTimerSession(UUID userId, StudySession session, StopTimerRequest req) {
        Instant now = Instant.now(clock);
        Instant endedAt = now.isBefore(session.getStartedAt()) ? session.getStartedAt() : now;
        long elapsedSeconds = Math.max(0L, Duration.between(session.getStartedAt(), endedAt).getSeconds());
        int durationMinutes = (int) Math.max(1L, Math.min(1440L, (elapsedSeconds + 59L) / 60L));

        session.setEndedAt(endedAt);
        session.setDurationMinutes(durationMinutes);
        session.setStatus(StudySession.STATUS_COMPLETED);
        if (req != null && req.notes() != null) {
            session.setNotes(StringUtils.hasText(req.notes()) ? req.notes().trim() : null);
        }
        session = sessionRepository.saveAndFlush(session);

        recalculateStreakForDate(userId, session.getSessionDate());
        return toSessionDto(session);
    }

    private void recalculateStreakForDate(UUID userId, LocalDate activityDate) {
        int minutesStudied = (int) Math.min(
                Integer.MAX_VALUE,
                sessionRepository.sumCompletedMinutesByUserIdAndDate(userId, activityDate)
        );
        int goalsCompleted = (int) goalRepository.countByUserIdAndGoalDateAndCompletedTrue(userId, activityDate);
        boolean qualified = minutesStudied > 0 || goalsCompleted > 0;

        StreakHistory entry = streakRepository.findByUserIdAndActivityDate(userId, activityDate)
                .orElseGet(() -> {
                    StreakHistory created = new StreakHistory();
                    created.setUserId(userId);
                    created.setActivityDate(activityDate);
                    return created;
                });
        entry.setMinutesStudied(minutesStudied);
        entry.setGoalsCompleted(goalsCompleted);
        entry.setStreakQualified(qualified);
        streakRepository.saveAndFlush(entry);

        List<StreakHistory> allRows = streakRepository.findByUserIdOrderByActivityDateAsc(userId);
        LocalDate prevDate = null;
        int prevStreak = 0;
        for (StreakHistory row : allRows) {
            if (!row.isStreakQualified()) {
                row.setStreakCount(0);
            } else if (prevDate != null && row.getActivityDate().equals(prevDate.plusDays(1)) && prevStreak > 0) {
                row.setStreakCount(prevStreak + 1);
            } else {
                row.setStreakCount(1);
            }
            prevDate = row.getActivityDate();
            prevStreak = row.getStreakCount();
        }
        streakRepository.saveAll(allRows);
    }

    private int computeIntensityLevel(int minutesStudied, int goalsCompleted) {
        if (minutesStudied <= 0 && goalsCompleted <= 0) {
            return 0;
        }
        if (minutesStudied >= 120) {
            return 4;
        }
        if (minutesStudied >= 60) {
            return 3;
        }
        if (minutesStudied >= 30 || (minutesStudied >= 15 && goalsCompleted >= 2)) {
            return 2;
        }
        return 1;
    }

    private ZoneId resolveUserZoneId(UUID userId) {
        try {
            String tz = studentProfileService.getCurrentProfile(userId).timezone();
            if (StringUtils.hasText(tz)) {
                return ZoneId.of(tz.trim());
            }
        } catch (Exception ignored) {
            // Fall back cleanly if profile missing (e.g., Admin account) or invalid TZ
        }
        return ZoneId.of(DEFAULT_TIMEZONE);
    }

    private List<RecommendedTopicDto> safeRecommendedTopics(UUID userId) {
        try {
            return roadmapService.getNextRecommended(userId);
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private Domain safeActiveDomain(UUID domainId) {
        if (domainId == null) {
            return null;
        }
        try {
            return domainCatalogService.getActiveDomainOrThrow(domainId);
        } catch (Exception ignored) {
            return null;
        }
    }

    private Topic safeActiveTopic(UUID topicId) {
        if (topicId == null) {
            return null;
        }
        try {
            return domainCatalogService.getActiveTopicOrThrow(topicId);
        } catch (Exception ignored) {
            return null;
        }
    }

    private DailyGoalDto toGoalDto(DailyGoal g) {
        return new DailyGoalDto(
                g.getId(),
                g.getGoalDate(),
                g.getSlotType(),
                g.getSlotNumber(),
                g.getTitle(),
                g.getDomain() != null ? g.getDomain().getId() : null,
                g.getDomain() != null ? g.getDomain().getName() : null,
                g.getTopic() != null ? g.getTopic().getId() : null,
                g.getTopic() != null ? g.getTopic().getTitle() : null,
                g.getTargetMinutes(),
                g.isCompleted(),
                g.getCompletedAt(),
                g.getCreatedAt()
        );
    }

    private StudySessionDto toSessionDto(StudySession s) {
        return new StudySessionDto(
                s.getId(),
                s.getSessionDate(),
                s.getMode(),
                s.getStatus(),
                s.getStartedAt(),
                s.getEndedAt(),
                s.getDurationMinutes() != null ? s.getDurationMinutes() : 0,
                s.getDomain() != null ? s.getDomain().getId() : null,
                s.getDomain() != null ? s.getDomain().getName() : null,
                s.getTopic() != null ? s.getTopic().getId() : null,
                s.getTopic() != null ? s.getTopic().getTitle() : null,
                s.getSubtopic() != null ? s.getSubtopic().getId() : null,
                s.getSubtopic() != null ? s.getSubtopic().getTitle() : null,
                s.getNotes()
        );
    }
}
