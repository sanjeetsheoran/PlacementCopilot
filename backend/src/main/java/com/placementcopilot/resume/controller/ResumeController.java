package com.placementcopilot.resume.controller;

import com.placementcopilot.common.security.SecurityUtils;
import com.placementcopilot.resume.dto.AnalyzeResumeRequest;
import com.placementcopilot.resume.dto.MatchJdRequest;
import com.placementcopilot.resume.dto.ResumeAnalysisDto;
import com.placementcopilot.resume.dto.ResumeAnalysisHistoryItemDto;
import com.placementcopilot.resume.dto.ResumeDetailDto;
import com.placementcopilot.resume.dto.ResumeJdMatchDto;
import com.placementcopilot.resume.dto.ResumeSummaryDto;
import com.placementcopilot.resume.service.ResumeAiService;
import com.placementcopilot.resume.service.ResumeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/resumes")
@PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
@Tag(name = "Resume & JD Matching", description = "Secure PDF/DOCX resume storage, text extraction, ATS analyzer, and JD matching")
public class ResumeController {

    private final ResumeService resumeService;
    private final ResumeAiService resumeAiService;

    public ResumeController(ResumeService resumeService, ResumeAiService resumeAiService) {
        this.resumeService = resumeService;
        this.resumeAiService = resumeAiService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload and parse a PDF or DOCX resume (max 5 MB)")
    public ResponseEntity<ResumeSummaryDto> uploadResume(
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) Boolean isPrimary
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(resumeService.uploadResume(SecurityUtils.getCurrentUserId(), file, isPrimary));
    }

    @GetMapping
    @Operation(summary = "List resumes owned by current user")
    public ResponseEntity<List<ResumeSummaryDto>> listResumes() {
        return ResponseEntity.ok(resumeService.listResumes(SecurityUtils.getCurrentUserId()));
    }

    @GetMapping("/analyses")
    @Operation(summary = "List chronological ATS & JD Match analysis history owned by current user")
    public ResponseEntity<List<ResumeAnalysisHistoryItemDto>> listAnalysisHistory() {
        return ResponseEntity.ok(resumeService.listAllAnalyses(SecurityUtils.getCurrentUserId()));
    }

    @GetMapping("/{resumeId}")
    @Operation(summary = "Get resume metadata, extracted text preview, and saved AI analyses")
    public ResponseEntity<ResumeDetailDto> getResumeDetail(@PathVariable UUID resumeId) {
        return ResponseEntity.ok(resumeService.getResumeDetail(SecurityUtils.getCurrentUserId(), resumeId));
    }

    @GetMapping("/{resumeId}/download")
    @Operation(summary = "Download original uploaded resume bytes securely")
    public ResponseEntity<Resource> downloadResume(@PathVariable UUID resumeId) {
        ResumeService.DownloadedResume file = resumeService.downloadResume(SecurityUtils.getCurrentUserId(), resumeId);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.filename(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.bytes().length)
                .body(new ByteArrayResource(file.bytes()));
    }

    @PatchMapping("/{resumeId}/primary")
    @Operation(summary = "Set selected resume as primary")
    public ResponseEntity<ResumeSummaryDto> setPrimary(@PathVariable UUID resumeId) {
        return ResponseEntity.ok(resumeService.setPrimary(SecurityUtils.getCurrentUserId(), resumeId));
    }

    @DeleteMapping("/{resumeId}")
    @Operation(summary = "Delete a resume and its stored file")
    public ResponseEntity<Void> deleteResume(@PathVariable UUID resumeId) {
        resumeService.deleteResume(SecurityUtils.getCurrentUserId(), resumeId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{resumeId}/analyze")
    @Operation(summary = "Run Gemini-powered ATS review on a resume")
    public ResponseEntity<ResumeAnalysisDto> analyzeResume(
            @PathVariable UUID resumeId,
            @Valid @RequestBody(required = false) AnalyzeResumeRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(resumeAiService.analyzeResume(SecurityUtils.getCurrentUserId(), resumeId, request));
    }

    @PostMapping("/{resumeId}/match-jd")
    @Operation(summary = "Match resume against a job description and map skill gaps to syllabus topics")
    public ResponseEntity<ResumeJdMatchDto> matchJobDescription(
            @PathVariable UUID resumeId,
            @Valid @RequestBody MatchJdRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(resumeAiService.matchJobDescription(SecurityUtils.getCurrentUserId(), resumeId, request));
    }
}
