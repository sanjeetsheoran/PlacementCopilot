package com.placementcopilot.admin.controller;

import com.placementcopilot.admin.dto.AdminDomainDto;
import com.placementcopilot.admin.dto.AdminLearningResourceDto;
import com.placementcopilot.admin.dto.AdminSubtopicDto;
import com.placementcopilot.admin.dto.AdminTopicDto;
import com.placementcopilot.admin.dto.CreateDomainRequest;
import com.placementcopilot.admin.dto.CreatePrerequisiteRequest;
import com.placementcopilot.admin.dto.CreateResourceRequest;
import com.placementcopilot.admin.dto.CreateSubtopicRequest;
import com.placementcopilot.admin.dto.CreateSyllabusVersionRequest;
import com.placementcopilot.admin.dto.CreateTopicRequest;
import com.placementcopilot.admin.dto.DomainTopicMappingDto;
import com.placementcopilot.admin.dto.PrerequisiteEdgeDto;
import com.placementcopilot.admin.dto.SyllabusValidationReportDto;
import com.placementcopilot.admin.dto.SyllabusVersionDto;
import com.placementcopilot.admin.dto.UpdateDomainRequest;
import com.placementcopilot.admin.dto.UpdateDomainTopicsRequest;
import com.placementcopilot.admin.dto.UpdateResourceRequest;
import com.placementcopilot.admin.dto.UpdateSubtopicRequest;
import com.placementcopilot.admin.dto.UpdateTopicRequest;
import com.placementcopilot.admin.service.AdminSyllabusService;
import com.placementcopilot.common.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Syllabus & Domains", description = "Admin-only domain, canonical topic, subtopic, prerequisite, and syllabus version management")
public class AdminSyllabusController {

    private final AdminSyllabusService adminSyllabusService;

    public AdminSyllabusController(AdminSyllabusService adminSyllabusService) {
        this.adminSyllabusService = adminSyllabusService;
    }

    // ==================== Domains ====================

    @GetMapping("/domains")
    @Operation(summary = "List all domains including inactive")
    public ResponseEntity<List<AdminDomainDto>> listAllDomains() {
        return ResponseEntity.ok(adminSyllabusService.listAllDomains());
    }

    @PostMapping("/domains")
    @Operation(summary = "Create a new domain")
    public ResponseEntity<AdminDomainDto> createDomain(
            @Valid @RequestBody CreateDomainRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminSyllabusService.createDomain(request, extractClientIp(httpRequest)));
    }

    @PutMapping("/domains/{domainId}")
    @Operation(summary = "Update or activate/deactivate a domain")
    public ResponseEntity<AdminDomainDto> updateDomain(
            @PathVariable UUID domainId,
            @Valid @RequestBody UpdateDomainRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminSyllabusService.updateDomain(domainId, request, extractClientIp(httpRequest)));
    }

    // ==================== Canonical Topics & Domain Mappings ====================

    @GetMapping("/topics")
    @Operation(summary = "List all canonical topics with subtopics, prerequisites, and domain mappings")
    public ResponseEntity<List<AdminTopicDto>> listAllTopics() {
        return ResponseEntity.ok(adminSyllabusService.listAllTopics());
    }

    @PostMapping("/topics")
    @Operation(summary = "Create a canonical main topic and optionally map it to domains")
    public ResponseEntity<AdminTopicDto> createTopic(
            @Valid @RequestBody CreateTopicRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminSyllabusService.createTopic(request, extractClientIp(httpRequest)));
    }

    @PutMapping("/topics/{topicId}")
    @Operation(summary = "Update a canonical main topic and weight")
    public ResponseEntity<AdminTopicDto> updateTopic(
            @PathVariable UUID topicId,
            @Valid @RequestBody UpdateTopicRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminSyllabusService.updateTopic(topicId, request, extractClientIp(httpRequest)));
    }

    @GetMapping("/domains/{domainId}/topics")
    @Operation(summary = "Get domain-topic mappings for a domain and syllabus version")
    public ResponseEntity<List<DomainTopicMappingDto>> getDomainTopics(
            @PathVariable UUID domainId,
            @RequestParam(required = false) UUID syllabusVersionId
    ) {
        return ResponseEntity.ok(adminSyllabusService.getDomainTopicMappings(domainId, syllabusVersionId));
    }

    @PutMapping("/domains/{domainId}/topics")
    @Operation(summary = "Update domain-topic mapping and ordering for a syllabus version")
    public ResponseEntity<List<DomainTopicMappingDto>> replaceDomainTopics(
            @PathVariable UUID domainId,
            @Valid @RequestBody UpdateDomainTopicsRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(
                adminSyllabusService.replaceDomainTopics(domainId, request, extractClientIp(httpRequest))
        );
    }

    // ==================== Subtopics (Strict 2nd Level) ====================

    @PostMapping("/topics/{topicId}/subtopics")
    @Operation(summary = "Add a subtopic under a main topic")
    public ResponseEntity<AdminSubtopicDto> createSubtopic(
            @PathVariable UUID topicId,
            @Valid @RequestBody CreateSubtopicRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminSyllabusService.createSubtopic(topicId, request, extractClientIp(httpRequest)));
    }

    @PutMapping("/subtopics/{subtopicId}")
    @Operation(summary = "Update a subtopic")
    public ResponseEntity<AdminSubtopicDto> updateSubtopic(
            @PathVariable UUID subtopicId,
            @Valid @RequestBody UpdateSubtopicRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(
                adminSyllabusService.updateSubtopic(subtopicId, request, extractClientIp(httpRequest))
        );
    }

    @DeleteMapping("/subtopics/{subtopicId}")
    @Operation(summary = "Delete or deactivate a subtopic")
    public ResponseEntity<Void> deleteSubtopic(
            @PathVariable UUID subtopicId,
            HttpServletRequest httpRequest
    ) {
        adminSyllabusService.deleteSubtopic(subtopicId, extractClientIp(httpRequest));
        return ResponseEntity.noContent().build();
    }

    // ==================== Prerequisites DAG ====================

    @GetMapping("/prerequisites")
    @Operation(summary = "List all topic prerequisite edges")
    public ResponseEntity<List<PrerequisiteEdgeDto>> listPrerequisites() {
        return ResponseEntity.ok(adminSyllabusService.listPrerequisites());
    }

    @PostMapping("/prerequisites")
    @Operation(summary = "Add a prerequisite edge between main topics (rejects cycles)")
    public ResponseEntity<PrerequisiteEdgeDto> createPrerequisite(
            @Valid @RequestBody CreatePrerequisiteRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminSyllabusService.createPrerequisite(request, extractClientIp(httpRequest)));
    }

    @DeleteMapping("/prerequisites/{edgeId}")
    @Operation(summary = "Remove a prerequisite edge")
    public ResponseEntity<Void> deletePrerequisite(
            @PathVariable UUID edgeId,
            HttpServletRequest httpRequest
    ) {
        adminSyllabusService.deletePrerequisite(edgeId, extractClientIp(httpRequest));
        return ResponseEntity.noContent().build();
    }

    // ==================== Learning Resources ====================

    @GetMapping("/resources")
    @Operation(summary = "List learning resources (optionally filtered by topicId)")
    public ResponseEntity<List<AdminLearningResourceDto>> listResources(
            @RequestParam(required = false) UUID topicId
    ) {
        return ResponseEntity.ok(adminSyllabusService.listResources(topicId));
    }

    @PostMapping("/resources")
    @Operation(summary = "Create a learning resource for a topic or subtopic")
    public ResponseEntity<AdminLearningResourceDto> createResource(
            @Valid @RequestBody CreateResourceRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminSyllabusService.createResource(request, extractClientIp(httpRequest)));
    }

    @PutMapping("/resources/{resourceId}")
    @Operation(summary = "Update a learning resource")
    public ResponseEntity<AdminLearningResourceDto> updateResource(
            @PathVariable UUID resourceId,
            @Valid @RequestBody UpdateResourceRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(
                adminSyllabusService.updateResource(resourceId, request, extractClientIp(httpRequest))
        );
    }

    @DeleteMapping("/resources/{resourceId}")
    @Operation(summary = "Delete a learning resource")
    public ResponseEntity<Void> deleteResource(
            @PathVariable UUID resourceId,
            HttpServletRequest httpRequest
    ) {
        adminSyllabusService.deleteResource(resourceId, extractClientIp(httpRequest));
        return ResponseEntity.noContent().build();
    }

    // ==================== Syllabus Versions & Publication ====================

    @GetMapping("/syllabus-versions")
    @Operation(summary = "List all syllabus versions (DRAFT, PUBLISHED, ARCHIVED)")
    public ResponseEntity<List<SyllabusVersionDto>> listSyllabusVersions() {
        return ResponseEntity.ok(adminSyllabusService.listSyllabusVersions());
    }

    @PostMapping("/syllabus-versions")
    @Operation(summary = "Create a new DRAFT syllabus version (optionally cloning mappings)")
    public ResponseEntity<SyllabusVersionDto> createSyllabusVersion(
            @Valid @RequestBody CreateSyllabusVersionRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminSyllabusService.createSyllabusVersion(request, extractClientIp(httpRequest)));
    }

    @GetMapping("/syllabus-versions/{versionId}/validate")
    @Operation(summary = "Validate a syllabus version before publication")
    public ResponseEntity<SyllabusValidationReportDto> validateSyllabusVersion(@PathVariable UUID versionId) {
        return ResponseEntity.ok(adminSyllabusService.validateSyllabusVersion(versionId));
    }

    @PostMapping("/syllabus-versions/{versionId}/publish")
    @Operation(summary = "Validate and publish a syllabus version")
    public ResponseEntity<SyllabusVersionDto> publishSyllabusVersion(
            @PathVariable UUID versionId,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(
                adminSyllabusService.publishSyllabusVersion(
                        versionId,
                        SecurityUtils.getCurrentUserId(),
                        extractClientIp(httpRequest)
                )
        );
    }

    @PostMapping("/syllabus-versions/{versionId}/deactivate")
    @Operation(summary = "Deactivate (archive) a syllabus version")
    public ResponseEntity<SyllabusVersionDto> deactivateSyllabusVersion(
            @PathVariable UUID versionId,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(
                adminSyllabusService.deactivateSyllabusVersion(versionId, extractClientIp(httpRequest))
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
