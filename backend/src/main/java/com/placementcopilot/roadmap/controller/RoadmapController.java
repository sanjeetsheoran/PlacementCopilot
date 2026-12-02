package com.placementcopilot.roadmap.controller;

import com.placementcopilot.common.dto.PageResponse;
import com.placementcopilot.common.security.SecurityUtils;
import com.placementcopilot.roadmap.dto.CompletedVaultTopicDto;
import com.placementcopilot.roadmap.dto.RecommendedTopicDto;
import com.placementcopilot.roadmap.dto.RoadmapTopicDetailDto;
import com.placementcopilot.roadmap.dto.TrackStudyQueueDto;
import com.placementcopilot.roadmap.service.RoadmapService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/roadmap")
@Tag(name = "Smart Roadmap", description = "Prerequisite-aware track queues, topic details, and Completed Vault")
public class RoadmapController {

    private final RoadmapService roadmapService;

    public RoadmapController(RoadmapService roadmapService) {
        this.roadmapService = roadmapService;
    }

    @GetMapping("/tracks/{domainId}/queue")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
    @Operation(summary = "Get personalized study queue for an enrolled track")
    public ResponseEntity<TrackStudyQueueDto> getTrackQueue(
            @PathVariable UUID domainId,
            @RequestParam(defaultValue = "ALL") String status
    ) {
        return ResponseEntity.ok(
                roadmapService.getTrackQueue(SecurityUtils.getCurrentUserId(), domainId, status)
        );
    }

    @GetMapping("/topics/{topicId}")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
    @Operation(summary = "Get canonical main topic detail with prerequisite explanation and subtopics")
    public ResponseEntity<RoadmapTopicDetailDto> getTopicDetail(@PathVariable UUID topicId) {
        return ResponseEntity.ok(
                roadmapService.getTopicDetail(SecurityUtils.getCurrentUserId(), topicId)
        );
    }

    @GetMapping("/vault")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
    @Operation(summary = "Get paginated Completed Vault of finished canonical topics")
    public ResponseEntity<PageResponse<CompletedVaultTopicDto>> getCompletedVault(
            @RequestParam(required = false) UUID domainId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                roadmapService.getCompletedVault(SecurityUtils.getCurrentUserId(), domainId, search, page, size)
        );
    }

    @GetMapping("/next-recommended")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
    @Operation(summary = "Get next recommended unlocked topics across enrolled tracks")
    public ResponseEntity<List<RecommendedTopicDto>> getNextRecommended() {
        return ResponseEntity.ok(
                roadmapService.getNextRecommended(SecurityUtils.getCurrentUserId())
        );
    }
}
