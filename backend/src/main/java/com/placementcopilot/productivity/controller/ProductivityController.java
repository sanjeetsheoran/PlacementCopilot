package com.placementcopilot.productivity.controller;

import com.placementcopilot.common.dto.PageResponse;
import com.placementcopilot.common.security.SecurityUtils;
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
import com.placementcopilot.productivity.service.ProductivityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/productivity")
@PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
@Tag(name = "Daily Productivity & Streaks", description = "Daily goal slots, live study timer, manual study sessions, streaks, and heatmap")
public class ProductivityController {

    private final ProductivityService productivityService;

    public ProductivityController(ProductivityService productivityService) {
        this.productivityService = productivityService;
    }

    // ==================== Daily Goals ====================

    @GetMapping("/goals")
    @Operation(summary = "Get daily goals for a local date (auto-initializes 3 core slots)")
    public ResponseEntity<DailyGoalsResponse> getGoals(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(
                productivityService.getGoalsForDate(SecurityUtils.getCurrentUserId(), date)
        );
    }

    @PostMapping("/goals")
    @Operation(summary = "Create a custom daily goal")
    public ResponseEntity<DailyGoalDto> createCustomGoal(
            @Valid @RequestBody CreateCustomGoalRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productivityService.createCustomGoal(SecurityUtils.getCurrentUserId(), request));
    }

    @PatchMapping("/goals/{goalId}")
    @Operation(summary = "Update a daily goal title, topic link, or completion status")
    public ResponseEntity<DailyGoalDto> updateGoal(
            @PathVariable UUID goalId,
            @Valid @RequestBody UpdateDailyGoalRequest request
    ) {
        return ResponseEntity.ok(
                productivityService.updateGoal(SecurityUtils.getCurrentUserId(), goalId, request)
        );
    }

    @DeleteMapping("/goals/{goalId}")
    @Operation(summary = "Delete a custom daily goal (core slots cannot be deleted)")
    public ResponseEntity<Void> deleteGoal(@PathVariable UUID goalId) {
        productivityService.deleteCustomGoal(SecurityUtils.getCurrentUserId(), goalId);
        return ResponseEntity.noContent().build();
    }

    // ==================== Study Sessions & Live Timer ====================

    @PostMapping("/sessions/timer/start")
    @Operation(summary = "Start an active live study timer session")
    public ResponseEntity<StudySessionDto> startTimer(
            @Valid @RequestBody(required = false) StartTimerRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productivityService.startTimer(SecurityUtils.getCurrentUserId(), request));
    }

    @GetMapping("/sessions/timer/active")
    @Operation(summary = "Get currently running study timer session, or 204 if none active")
    public ResponseEntity<StudySessionDto> getActiveTimer() {
        return productivityService.getActiveTimer(SecurityUtils.getCurrentUserId())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/sessions/timer/stop")
    @Operation(summary = "Stop the currently active study timer session")
    public ResponseEntity<StudySessionDto> stopActiveTimer(
            @Valid @RequestBody(required = false) StopTimerRequest request
    ) {
        return ResponseEntity.ok(
                productivityService.stopActiveTimer(SecurityUtils.getCurrentUserId(), request)
        );
    }

    @PostMapping("/sessions/timer/{sessionId}/stop")
    @Operation(summary = "Stop a specific active study timer session owned by current user")
    public ResponseEntity<StudySessionDto> stopTimerById(
            @PathVariable UUID sessionId,
            @Valid @RequestBody(required = false) StopTimerRequest request
    ) {
        return ResponseEntity.ok(
                productivityService.stopTimerById(SecurityUtils.getCurrentUserId(), sessionId, request)
        );
    }

    @PostMapping("/sessions/manual")
    @Operation(summary = "Log a completed manual study session")
    public ResponseEntity<StudySessionDto> logManualSession(
            @Valid @RequestBody LogManualSessionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productivityService.logManualSession(SecurityUtils.getCurrentUserId(), request));
    }

    @GetMapping("/sessions")
    @Operation(summary = "List paginated study sessions for current user")
    public ResponseEntity<PageResponse<StudySessionDto>> listSessions(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                productivityService.listSessions(SecurityUtils.getCurrentUserId(), from, to, page, size)
        );
    }

    // ==================== Streaks & Analytics ====================

    @GetMapping("/streak")
    @Operation(summary = "Get current streak, longest streak, and today's activity summary")
    public ResponseEntity<StreakSummaryDto> getStreakSummary() {
        return ResponseEntity.ok(
                productivityService.getStreakSummary(SecurityUtils.getCurrentUserId())
        );
    }

    @GetMapping("/heatmap")
    @Operation(summary = "Get consecutive-day study activity heatmap")
    public ResponseEntity<List<HeatmapDayDto>> getHeatmap(
            @RequestParam(defaultValue = "90") int days
    ) {
        return ResponseEntity.ok(
                productivityService.getHeatmap(SecurityUtils.getCurrentUserId(), days)
        );
    }

    @GetMapping("/weekly-summary")
    @Operation(summary = "Get 7-day study minutes and goals summary")
    public ResponseEntity<WeeklySummaryDto> getWeeklySummary() {
        return ResponseEntity.ok(
                productivityService.getWeeklySummary(SecurityUtils.getCurrentUserId())
        );
    }
}
