package com.placementcopilot.domain.controller;

import com.placementcopilot.common.security.SecurityUtils;
import com.placementcopilot.domain.dto.DomainSummaryDto;
import com.placementcopilot.domain.dto.DomainSyllabusDto;
import com.placementcopilot.domain.dto.EnrollDomainRequest;
import com.placementcopilot.domain.dto.EnrolledDomainDto;
import com.placementcopilot.domain.dto.UpdateEnrolledDomainsRequest;
import com.placementcopilot.domain.service.DomainCatalogService;
import com.placementcopilot.domain.service.DomainEnrollmentService;
import com.placementcopilot.progress.dto.ReadinessSummaryDto;
import com.placementcopilot.progress.dto.TrackReadinessDto;
import com.placementcopilot.progress.service.ProgressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/domains")
@Tag(name = "Domains & Syllabus", description = "Active career domains, student domain enrollment, and published syllabus")
public class DomainController {

    private final DomainCatalogService domainCatalogService;
    private final DomainEnrollmentService domainEnrollmentService;
    private final ProgressService progressService;

    public DomainController(
            DomainCatalogService domainCatalogService,
            DomainEnrollmentService domainEnrollmentService,
            ProgressService progressService
    ) {
        this.domainCatalogService = domainCatalogService;
        this.domainEnrollmentService = domainEnrollmentService;
        this.progressService = progressService;
    }

    @GetMapping
    @Operation(summary = "List all active career domains and Common Foundation")
    public ResponseEntity<List<DomainSummaryDto>> listActiveDomains() {
        return ResponseEntity.ok(domainCatalogService.listActiveDomains());
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
    @Operation(summary = "List domains enrolled by current user including Common Foundation")
    public ResponseEntity<List<EnrolledDomainDto>> getMyDomains() {
        UUID userId = SecurityUtils.getCurrentUserId();
        List<EnrolledDomainDto> enrolled = domainEnrollmentService.getMyDomains(userId);
        return ResponseEntity.ok(enrichWithReadiness(userId, enrolled));
    }

    @PutMapping("/me")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
    @Operation(summary = "Update enrolled career domains (Common Foundation is always retained)")
    public ResponseEntity<List<EnrolledDomainDto>> replaceMyDomains(
            @Valid @RequestBody UpdateEnrolledDomainsRequest request
    ) {
        UUID userId = SecurityUtils.getCurrentUserId();
        List<EnrolledDomainDto> updated = domainEnrollmentService.replaceMyDomains(userId, request);
        progressService.evictReadinessCache(userId);
        return ResponseEntity.ok(enrichWithReadiness(userId, updated));
    }

    @PostMapping("/me/{domainId}")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
    @Operation(summary = "Add an additional domain to current user's roadmap")
    public ResponseEntity<EnrolledDomainDto> enrollDomain(
            @PathVariable UUID domainId,
            @Valid @RequestBody(required = false) EnrollDomainRequest request
    ) {
        UUID userId = SecurityUtils.getCurrentUserId();
        BigDecimal weight = request != null ? request.priorityWeight() : null;
        EnrolledDomainDto enrolled = domainEnrollmentService.enrollDomain(userId, domainId, weight);
        progressService.evictReadinessCache(userId);
        List<EnrolledDomainDto> enriched = enrichWithReadiness(userId, List.of(enrolled));
        return ResponseEntity.status(HttpStatus.CREATED).body(enriched.get(0));
    }

    @DeleteMapping("/me/{domainId}")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
    @Operation(summary = "Remove a non-mandatory domain while preserving canonical topic progress")
    public ResponseEntity<Void> removeDomain(@PathVariable UUID domainId) {
        UUID userId = SecurityUtils.getCurrentUserId();
        domainEnrollmentService.removeDomain(userId, domainId);
        progressService.evictReadinessCache(userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{domainId}/syllabus")
    @Operation(summary = "Get active published two-level syllabus for a domain")
    public ResponseEntity<DomainSyllabusDto> getPublishedSyllabus(@PathVariable UUID domainId) {
        return ResponseEntity.ok(domainCatalogService.getPublishedDomainSyllabus(domainId));
    }

    private List<EnrolledDomainDto> enrichWithReadiness(UUID userId, List<EnrolledDomainDto> enrolled) {
        ReadinessSummaryDto summary = progressService.getReadinessSummary(userId);
        Map<UUID, BigDecimal> readinessByDomain = summary.tracks().stream()
                .collect(Collectors.toMap(TrackReadinessDto::domainId, TrackReadinessDto::readinessPercent));
        return enrolled.stream()
                .map(d -> new EnrolledDomainDto(
                        d.domainId(),
                        d.slug(),
                        d.name(),
                        d.description(),
                        d.mandatory(),
                        d.priorityWeight(),
                        readinessByDomain.getOrDefault(d.domainId(), BigDecimal.ZERO),
                        d.enrolledAt()
                ))
                .toList();
    }
}
