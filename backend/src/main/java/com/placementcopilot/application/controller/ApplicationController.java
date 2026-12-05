package com.placementcopilot.application.controller;

import com.placementcopilot.application.dto.ApplicationDetailDto;
import com.placementcopilot.application.dto.ApplicationSummaryDto;
import com.placementcopilot.application.dto.CreateApplicationRequest;
import com.placementcopilot.application.dto.MoveApplicationStageRequest;
import com.placementcopilot.application.dto.UpdateApplicationRequest;
import com.placementcopilot.application.service.ApplicationService;
import com.placementcopilot.common.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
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
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/applications")
@PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
@Tag(name = "Job Application Tracker", description = "Kanban placement application management and immutable stage transition timeline")
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping
    @Operation(summary = "List job applications for current user with optional stage/search filters")
    public ResponseEntity<List<ApplicationSummaryDto>> listApplications(
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) String search
    ) {
        return ResponseEntity.ok(
                applicationService.listApplications(SecurityUtils.getCurrentUserId(), stage, search)
        );
    }

    @PostMapping
    @Operation(summary = "Create a new job application with initial CREATED event")
    public ResponseEntity<ApplicationSummaryDto> createApplication(
            @Valid @RequestBody CreateApplicationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(applicationService.createApplication(SecurityUtils.getCurrentUserId(), request));
    }

    @GetMapping("/{applicationId}")
    @Operation(summary = "Get job application details and chronological application_events timeline")
    public ResponseEntity<ApplicationDetailDto> getApplicationDetail(@PathVariable UUID applicationId) {
        return ResponseEntity.ok(
                applicationService.getApplicationDetail(SecurityUtils.getCurrentUserId(), applicationId)
        );
    }

    @RequestMapping(value = "/{applicationId}", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @Operation(summary = "Update job application metadata and optional linked resume/domain")
    public ResponseEntity<ApplicationSummaryDto> updateApplication(
            @PathVariable UUID applicationId,
            @Valid @RequestBody UpdateApplicationRequest request
    ) {
        return ResponseEntity.ok(
                applicationService.updateApplication(SecurityUtils.getCurrentUserId(), applicationId, request)
        );
    }

    @PatchMapping("/{applicationId}/stage")
    @Operation(summary = "Move application stage and append immutable application_events record")
    public ResponseEntity<ApplicationSummaryDto> moveStage(
            @PathVariable UUID applicationId,
            @Valid @RequestBody MoveApplicationStageRequest request
    ) {
        return ResponseEntity.ok(
                applicationService.moveStage(SecurityUtils.getCurrentUserId(), applicationId, request)
        );
    }

    @DeleteMapping("/{applicationId}")
    @Operation(summary = "Delete a job application owned by current user")
    public ResponseEntity<Void> deleteApplication(@PathVariable UUID applicationId) {
        applicationService.deleteApplication(SecurityUtils.getCurrentUserId(), applicationId);
        return ResponseEntity.noContent().build();
    }
}
