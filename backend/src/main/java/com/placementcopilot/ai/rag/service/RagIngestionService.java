package com.placementcopilot.ai.rag.service;

import com.placementcopilot.admin.service.AuditLogService;
import com.placementcopilot.ai.rag.dto.IngestKnowledgeTextRequest;
import com.placementcopilot.ai.rag.dto.KnowledgeDocumentDto;
import com.placementcopilot.ai.rag.entity.KnowledgeDocument;
import com.placementcopilot.ai.rag.repository.KnowledgeDocumentRepository;
import com.placementcopilot.ai.rag.repository.RagVectorJdbcRepository;
import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.domain.entity.Domain;
import com.placementcopilot.domain.entity.Topic;
import com.placementcopilot.domain.service.DomainCatalogService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Service
public class RagIngestionService {

    private final KnowledgeDocumentRepository documentRepository;
    private final RagVectorJdbcRepository vectorJdbcRepository;
    private final DomainCatalogService domainCatalogService;
    private final RagChunker chunker;
    private final RagEmbeddingService embeddingService;
    private final AuditLogService auditLogService;
    private final TransactionTemplate transactionTemplate;

    public RagIngestionService(
            KnowledgeDocumentRepository documentRepository,
            RagVectorJdbcRepository vectorJdbcRepository,
            DomainCatalogService domainCatalogService,
            RagChunker chunker,
            RagEmbeddingService embeddingService,
            AuditLogService auditLogService,
            TransactionTemplate transactionTemplate
    ) {
        this.documentRepository = documentRepository;
        this.vectorJdbcRepository = vectorJdbcRepository;
        this.domainCatalogService = domainCatalogService;
        this.chunker = chunker;
        this.embeddingService = embeddingService;
        this.auditLogService = auditLogService;
        this.transactionTemplate = transactionTemplate;
    }

    public KnowledgeDocumentDto ingestFile(
            UUID adminUserId,
            MultipartFile file,
            String customTitle,
            UUID domainId,
            UUID topicId,
            String ipAddress
    ) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("EMPTY_FILE", "Please select a non-empty PDF or Markdown file");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("UNREADABLE_FILE", "Could not read uploaded knowledge document");
        }

        String rawName = StringUtils.hasText(file.getOriginalFilename()) ? file.getOriginalFilename().trim() : "document";
        String lower = rawName.toLowerCase(Locale.ROOT);
        String sourceType;
        String text;

        if (isPdfMagic(bytes)) {
            sourceType = KnowledgeDocument.SOURCE_PDF;
            text = extractPdfText(bytes);
        } else if (lower.endsWith(".md") || lower.endsWith(".markdown") || lower.endsWith(".txt")) {
            sourceType = KnowledgeDocument.SOURCE_MARKDOWN;
            text = new String(bytes, StandardCharsets.UTF_8);
        } else {
            throw new BadRequestException(
                    "INVALID_KNOWLEDGE_FILE",
                    "Only valid PDF (%PDF-) and Markdown/Text (.md, .txt) documents are supported"
            );
        }

        String title = StringUtils.hasText(customTitle) ? customTitle.trim() : rawName;
        return ingestNormalizedText(adminUserId, title, sourceType, text, domainId, topicId, ipAddress);
    }

    public KnowledgeDocumentDto ingestText(
            UUID adminUserId,
            IngestKnowledgeTextRequest req,
            String ipAddress
    ) {
        return ingestNormalizedText(
                adminUserId,
                req.title().trim(),
                req.sourceType(),
                req.content(),
                req.domainId(),
                req.topicId(),
                ipAddress
        );
    }

    /**
     * System-level ingestion used by startup seeders with no HTTP actor or user audit attribution.
     */
    public KnowledgeDocumentDto ingestSystemDocument(
            String title,
            String sourceType,
            String content,
            UUID domainId,
            UUID topicId
    ) {
        return ingestNormalizedText(
                null,
                title.trim(),
                sourceType,
                content,
                domainId,
                topicId,
                null
        );
    }

    @Transactional(readOnly = true)
    public List<KnowledgeDocumentDto> listDocuments() {
        return documentRepository.findAllWithRelationsOrderByCreatedAtDesc().stream()
                .map(d -> toDto(d, false))
                .toList();
    }

    @Transactional
    public void deleteDocument(UUID documentId, String ipAddress) {
        KnowledgeDocument doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Knowledge document not found"));

        Map<String, Object> beforeState = new LinkedHashMap<>();
        beforeState.put("id", doc.getId());
        beforeState.put("title", doc.getTitle());
        beforeState.put("checksum", doc.getSha256Checksum());
        beforeState.put("chunkCount", doc.getChunkCount());

        documentRepository.delete(doc);
        documentRepository.flush();

        auditLogService.record(
                "DELETE_RAG_DOCUMENT",
                "KNOWLEDGE_DOCUMENT",
                documentId,
                beforeState,
                null,
                ipAddress
        );
    }

    private KnowledgeDocumentDto ingestNormalizedText(
            UUID adminUserId,
            String title,
            String sourceType,
            String rawText,
            UUID domainId,
            UUID topicId,
            String ipAddress
    ) {
        String normalized = rawText == null ? "" : rawText.replace("\u0000", "").replace("\r\n", "\n").trim();
        if (!StringUtils.hasText(normalized)) {
            throw new BadRequestException("EMPTY_KNOWLEDGE_TEXT", "Document contains no extractable text");
        }

        String checksum = sha256Hex(normalized.getBytes(StandardCharsets.UTF_8));
        KnowledgeDocumentDto duplicateDto = transactionTemplate.execute(status ->
                documentRepository.findBySha256Checksum(checksum)
                        .filter(existing -> KnowledgeDocument.STATUS_INDEXED.equals(existing.getStatus()))
                        .map(existing -> toDto(existing, true))
                        .orElse(null)
        );
        if (duplicateDto != null) {
            return duplicateDto;
        }

        Domain domain = domainId != null ? domainCatalogService.getActiveDomainOrThrow(domainId) : null;
        Topic topic = topicId != null ? domainCatalogService.getActiveTopicOrThrow(topicId) : null;

        List<RagChunker.TextChunk> chunks = chunker.chunkText(normalized);
        if (chunks.isEmpty()) {
            throw new BadRequestException("EMPTY_KNOWLEDGE_TEXT", "Document produced zero text chunks");
        }

        List<float[]> vectors = new ArrayList<>(chunks.size());
        for (RagChunker.TextChunk chunk : chunks) {
            vectors.add(embeddingService.embed(adminUserId, chunk.content()));
        }

        KnowledgeDocumentDto savedDto = transactionTemplate.execute(status -> {
            Optional<KnowledgeDocument> doubleCheck = documentRepository.findBySha256Checksum(checksum);
            if (doubleCheck.isPresent()) {
                return toDto(doubleCheck.get(), true);
            }

            KnowledgeDocument doc = new KnowledgeDocument();
            doc.setTitle(title.length() > 255 ? title.substring(0, 255) : title);
            doc.setSourceType(sourceType);
            doc.setSha256Checksum(checksum);
            doc.setDomain(domain);
            doc.setTopic(topic);
            doc.setChunkCount(chunks.size());
            doc.setStatus(KnowledgeDocument.STATUS_INDEXED);
            doc.setUploadedBy(adminUserId);
            doc = documentRepository.saveAndFlush(doc);

            for (int i = 0; i < chunks.size(); i++) {
                RagChunker.TextChunk c = chunks.get(i);
                vectorJdbcRepository.insertChunkWithVector(
                        doc.getId(),
                        c.chunkIndex(),
                        c.content(),
                        c.tokenEstimate(),
                        c.charCount(),
                        domain != null ? domain.getId() : null,
                        topic != null ? topic.getId() : null,
                        vectors.get(i)
                );
            }

            Map<String, Object> afterState = new LinkedHashMap<>();
            afterState.put("id", doc.getId());
            afterState.put("title", doc.getTitle());
            afterState.put("sourceType", doc.getSourceType());
            afterState.put("chunkCount", doc.getChunkCount());
            afterState.put("domainId", domain != null ? domain.getId() : null);
            afterState.put("topicId", topic != null ? topic.getId() : null);

            if (adminUserId != null) {
                auditLogService.record(
                        "INGEST_RAG_DOCUMENT",
                        "KNOWLEDGE_DOCUMENT",
                        doc.getId(),
                        null,
                        afterState,
                        ipAddress
                );
            }

            return toDto(doc, false);
        });

        return savedDto;
    }

    private boolean isPdfMagic(byte[] bytes) {
        return bytes.length >= 5
                && bytes[0] == 0x25
                && bytes[1] == 0x50
                && bytes[2] == 0x44
                && bytes[3] == 0x46
                && bytes[4] == 0x2D;
    }

    private String extractPdfText(byte[] bytes) {
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            if (doc.isEncrypted()) {
                throw new BadRequestException("ENCRYPTED_FILE", "Password-protected PDF files are not supported");
            }
            return new PDFTextStripper().getText(doc);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestException("INVALID_KNOWLEDGE_FILE", "Could not extract text from PDF document");
        }
    }

    private String sha256Hex(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private KnowledgeDocumentDto toDto(KnowledgeDocument d, boolean duplicateSkipped) {
        return new KnowledgeDocumentDto(
                d.getId(),
                d.getTitle(),
                d.getSourceType(),
                d.getSha256Checksum(),
                d.getDomain() != null ? d.getDomain().getId() : null,
                d.getDomain() != null ? d.getDomain().getName() : null,
                d.getTopic() != null ? d.getTopic().getId() : null,
                d.getTopic() != null ? d.getTopic().getTitle() : null,
                d.getChunkCount() != null ? d.getChunkCount() : 0,
                d.getStatus(),
                duplicateSkipped,
                d.getCreatedAt()
        );
    }
}
