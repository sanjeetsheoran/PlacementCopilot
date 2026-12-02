package com.placementcopilot.admin.controller;

import com.placementcopilot.common.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Admin (Phase 1 RBAC Guard)", description = "Minimal admin authorization verification endpoint")
public class AdminStatusController {

    @GetMapping("/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Verify ROLE_ADMIN authorization boundary")
    public ResponseEntity<Map<String, Object>> getAdminStatus() {
        return ResponseEntity.ok(Map.of(
                "status", "AUTHORIZED",
                "adminUserId", SecurityUtils.getCurrentUserId(),
                "timestamp", Instant.now()
        ));
    }
}
