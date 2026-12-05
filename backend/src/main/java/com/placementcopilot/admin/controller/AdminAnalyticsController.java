package com.placementcopilot.admin.controller;

import com.placementcopilot.admin.dto.PlatformAnalyticsDto;
import com.placementcopilot.admin.service.AdminPlatformService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/analytics")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Platform Analytics", description = "Platform-wide student, domain, AI usage, and application funnel analytics")
public class AdminAnalyticsController {

    private final AdminPlatformService adminPlatformService;

    public AdminAnalyticsController(AdminPlatformService adminPlatformService) {
        this.adminPlatformService = adminPlatformService;
    }

    @GetMapping("/platform")
    @Operation(summary = "Get aggregated platform metrics from live PostgreSQL tables")
    public ResponseEntity<PlatformAnalyticsDto> getPlatformAnalytics() {
        return ResponseEntity.ok(adminPlatformService.getPlatformAnalytics());
    }
}
