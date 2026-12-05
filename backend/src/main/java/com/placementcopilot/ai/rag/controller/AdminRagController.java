package com.placementcopilot.ai.rag.controller;

import com.placementcopilot.ai.rag.dto.IngestKnowledgeTextRequest;
import com.placementcopilot.ai.rag.dto.KnowledgeDocumentDto;
import com.placementcopilot.ai.rag.service.RagIngestionService;
import com.placementcopilot.common.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/admin/rag")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Knowledge Base (RAG)", description = "Ingest, chunk, embed (768-d), and manage curated RAG study documents")
public class AdminRagController {

    private final RagIngestionService ingestionService;

    public AdminRagController(RagIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping(value = "/documents/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload PDF or Markdown document into pgvector RAG store")
    public ResponseEntity<KnowledgeDocumentDto> uploadDocument(
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) UUID domainId,
            @RequestParam(required = false) UUID topicId,
            HttpServletRequest httpRequest
    ) {
        KnowledgeDocumentDto dto = ingestionService.ingestFile(
                SecurityUtils.getCurrentUserId(),
                file,
                title,
                domainId,
                topicId,
                extractIp(httpRequest)
        );
        HttpStatus status = dto.duplicateSkipped() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(dto);
    }

    @PostMapping("/documents")
    @Operation(summary = "Ingest Markdown or Syllabus study notes into pgvector RAG store")
    public ResponseEntity<KnowledgeDocumentDto> ingestTextDocument(
            @Valid @RequestBody IngestKnowledgeTextRequest request,
            HttpServletRequest httpRequest
    ) {
        KnowledgeDocumentDto dto = ingestionService.ingestText(
                SecurityUtils.getCurrentUserId(),
                request,
                extractIp(httpRequest)
        );
        HttpStatus status = dto.duplicateSkipped() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(dto);
    }

    @GetMapping("/documents")
    @Operation(summary = "List indexed RAG knowledge documents")
    public ResponseEntity<List<KnowledgeDocumentDto>> listDocuments() {
        return ResponseEntity.ok(ingestionService.listDocuments());
    }

    @DeleteMapping("/documents/{documentId}")
    @Operation(summary = "Delete a RAG document and cascade-remove its vector chunks")
    public ResponseEntity<Void> deleteDocument(
            @PathVariable UUID documentId,
            HttpServletRequest httpRequest
    ) {
        ingestionService.deleteDocument(documentId, extractIp(httpRequest));
        return ResponseEntity.noContent().build();
    }

    private String extractIp(HttpServletRequest request) {
        if (request == null) return null;
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
