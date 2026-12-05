package com.placementcopilot.admin.controller;

import com.placementcopilot.admin.service.AdminPlatformService;
import com.placementcopilot.ai.dto.AiConfigDto;
import com.placementcopilot.ai.dto.UpdateAiConfigRequest;
import com.placementcopilot.common.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/ai-configs")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin AI Configurations", description = "Manage per-feature Gemini models, temperature, token limits, and daily quotas")
public class AdminAiConfigController {

    private final AdminPlatformService adminPlatformService;

    public AdminAiConfigController(AdminPlatformService adminPlatformService) {
        this.adminPlatformService = adminPlatformService;
    }

    @GetMapping
    @Operation(summary = "List all AI feature configurations")
    public ResponseEntity<List<AiConfigDto>> listAiConfigs() {
        return ResponseEntity.ok(adminPlatformService.listAiConfigs());
    }

    @PutMapping("/{featureKey}")
    @Operation(summary = "Update an AI feature configuration and record audit log")
    public ResponseEntity<AiConfigDto> updateAiConfig(
            @PathVariable String featureKey,
            @Valid @RequestBody UpdateAiConfigRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(
                adminPlatformService.updateAiConfig(
                        featureKey,
                        request,
                        SecurityUtils.getCurrentUserId(),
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
