package com.placementcopilot.admin.controller;

import com.placementcopilot.admin.dto.AdminStudentDetailDto;
import com.placementcopilot.admin.dto.AdminStudentSummaryDto;
import com.placementcopilot.admin.dto.UpdateStudentStatusRequest;
import com.placementcopilot.admin.service.AdminPlatformService;
import com.placementcopilot.common.dto.PageResponse;
import com.placementcopilot.common.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/students")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Students", description = "Admin student directory, readiness inspection, and account status controls")
public class AdminStudentController {

    private final AdminPlatformService adminPlatformService;

    public AdminStudentController(AdminPlatformService adminPlatformService) {
        this.adminPlatformService = adminPlatformService;
    }

    @GetMapping
    @Operation(summary = "List/search students with readiness and streak summaries")
    public ResponseEntity<PageResponse<AdminStudentSummaryDto>> listStudents(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(adminPlatformService.listStudents(search, active, page, size));
    }

    @GetMapping("/{userId}")
    @Operation(summary = "View student profile, track readiness, streak, and application summary")
    public ResponseEntity<AdminStudentDetailDto> getStudentDetail(@PathVariable UUID userId) {
        return ResponseEntity.ok(adminPlatformService.getStudentDetail(userId));
    }

    @PatchMapping("/{userId}/status")
    @Operation(summary = "Activate or deactivate a student account (audited, blocks self-deactivation)")
    public ResponseEntity<AdminStudentSummaryDto> updateStudentStatus(
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateStudentStatusRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(
                adminPlatformService.updateStudentStatus(
                        SecurityUtils.getCurrentUserId(),
                        userId,
                        request,
                        extractClientIp(httpRequest)
                )
        );
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
