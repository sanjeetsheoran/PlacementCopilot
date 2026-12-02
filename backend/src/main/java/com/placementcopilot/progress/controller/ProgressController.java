package com.placementcopilot.progress.controller;

import com.placementcopilot.common.security.SecurityUtils;
import com.placementcopilot.progress.dto.ReadinessSummaryDto;
import com.placementcopilot.progress.dto.SubtopicToggleResponse;
import com.placementcopilot.progress.dto.ToggleSubtopicProgressRequest;
import com.placementcopilot.progress.dto.ToggleTopicProgressRequest;
import com.placementcopilot.progress.dto.TopicNotesResponse;
import com.placementcopilot.progress.dto.TopicToggleResponse;
import com.placementcopilot.progress.dto.UpdateTopicNotesRequest;
import com.placementcopilot.progress.service.ProgressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/progress")
@Tag(name = "Progress & Readiness", description = "Topic/subtopic completion and readiness calculation")
public class ProgressController {

    private final ProgressService progressService;

    public ProgressController(ProgressService progressService) {
        this.progressService = progressService;
    }

    @PatchMapping("/subtopics/{subtopicId}")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
    @Operation(summary = "Mark an individual subtopic complete or incomplete")
    public ResponseEntity<SubtopicToggleResponse> toggleSubtopic(
            @PathVariable UUID subtopicId,
            @Valid @RequestBody ToggleSubtopicProgressRequest request
    ) {
        return ResponseEntity.ok(
                progressService.toggleSubtopic(SecurityUtils.getCurrentUserId(), subtopicId, request.completed())
        );
    }

    @PatchMapping("/topics/{topicId}")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
    @Operation(summary = "Manually mark a main topic and all its subtopics complete or incomplete")
    public ResponseEntity<TopicToggleResponse> toggleTopic(
            @PathVariable UUID topicId,
            @Valid @RequestBody ToggleTopicProgressRequest request
    ) {
        return ResponseEntity.ok(
                progressService.toggleTopic(
                        SecurityUtils.getCurrentUserId(),
                        topicId,
                        request.completed(),
                        request.notes()
                )
        );
    }

    @PatchMapping("/topics/{topicId}/notes")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
    @Operation(summary = "Update revision notes for a topic")
    public ResponseEntity<TopicNotesResponse> updateTopicNotes(
            @PathVariable UUID topicId,
            @Valid @RequestBody UpdateTopicNotesRequest request
    ) {
        return ResponseEntity.ok(
                progressService.updateTopicNotes(SecurityUtils.getCurrentUserId(), topicId, request.notes())
        );
    }

    @GetMapping("/readiness")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
    @Operation(summary = "Get per-track and deduplicated overall readiness breakdown")
    public ResponseEntity<ReadinessSummaryDto> getReadiness() {
        return ResponseEntity.ok(progressService.getReadinessSummary(SecurityUtils.getCurrentUserId()));
    }
}
