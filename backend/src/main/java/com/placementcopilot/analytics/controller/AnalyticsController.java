package com.placementcopilot.analytics.controller;

import com.placementcopilot.analytics.dto.StudentActivityTrendDto;
import com.placementcopilot.analytics.dto.StudentDashboardOverviewDto;
import com.placementcopilot.analytics.service.StudentAnalyticsService;
import com.placementcopilot.common.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
@PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
@Tag(name = "Student Analytics", description = "Real-time student readiness, productivity, AI evaluation, and job funnel metrics")
public class AnalyticsController {

    private final StudentAnalyticsService analyticsService;

    public AnalyticsController(StudentAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/student/overview")
    @Operation(summary = "Get aggregated live dashboard overview metrics for current student")
    public ResponseEntity<StudentDashboardOverviewDto> getStudentOverview() {
        return ResponseEntity.ok(
                analyticsService.getStudentOverview(SecurityUtils.getCurrentUserId())
        );
    }

    @GetMapping("/student/trend")
    @Operation(summary = "Get daily study minutes, goals, and application activity trend")
    public ResponseEntity<StudentActivityTrendDto> getActivityTrend(
            @RequestParam(defaultValue = "30") int days
    ) {
        return ResponseEntity.ok(
                analyticsService.getActivityTrend(SecurityUtils.getCurrentUserId(), days)
        );
    }
}
