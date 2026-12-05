package com.placementcopilot.ai.rag.service;

import com.placementcopilot.ai.rag.dto.RagCitationDto;
import com.placementcopilot.ai.rag.repository.KnowledgeDocumentRepository;
import com.placementcopilot.ai.rag.repository.RagVectorJdbcRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class RagRetrievalService {

    private static final Logger log = LoggerFactory.getLogger(RagRetrievalService.class);
    public static final int DEFAULT_TOP_K = 4;
    public static final int RETRIEVAL_CANDIDATE_POOL = 8;
    public static final double DEFAULT_MIN_SIMILARITY = 0.65;
    public static final double RRF_K = 60.0;
    private static final int MAX_CONTEXT_CHARS = 7500;

    private final KnowledgeDocumentRepository documentRepository;
    private final RagEmbeddingService embeddingService;
    private final RagVectorJdbcRepository vectorJdbcRepository;

    public RagRetrievalService(
            KnowledgeDocumentRepository documentRepository,
            RagEmbeddingService embeddingService,
            RagVectorJdbcRepository vectorJdbcRepository
    ) {
        this.documentRepository = documentRepository;
        this.embeddingService = embeddingService;
        this.vectorJdbcRepository = vectorJdbcRepository;
    }

    public RagRetrievalContext retrieveForQuery(UUID userId, String queryText, UUID domainId, UUID topicId) {
        return retrieveForQuery(userId, queryText, domainId, topicId, null);
    }

    public RagRetrievalContext retrieveForQuery(
            UUID userId,
            String queryText,
            UUID domainId,
            UUID topicId,
            String enrichmentTerms
    ) {
        if (!StringUtils.hasText(queryText) || documentRepository.count() == 0) {
            return RagRetrievalContext.empty();
        }

        String enrichedQuery = StringUtils.hasText(enrichmentTerms)
                ? (queryText.trim() + " " + enrichmentTerms.trim()).trim()
                : queryText.trim();

        int candidatePool = RETRIEVAL_CANDIDATE_POOL;
        List<RagVectorJdbcRepository.RetrievedChunkRow> semanticRows = List.of();
        try {
            float[] queryVector = embeddingService.embed(userId, enrichedQuery);
            semanticRows = vectorJdbcRepository.findTopSimilarChunks(
                    queryVector,
                    domainId,
                    topicId,
                    DEFAULT_MIN_SIMILARITY,
                    candidatePool
            );
            if (semanticRows.isEmpty() && topicId != null) {
                // Broaden from specific topic filter to domain-level knowledge if topic had no chunks
                semanticRows = vectorJdbcRepository.findTopSimilarChunks(
                        queryVector,
                        domainId,
                        null,
                        DEFAULT_MIN_SIMILARITY,
                        candidatePool
                );
            }
        } catch (Exception ex) {
            // Degrade semantic vector leg gracefully so lexical/keyword retrieval still operates
            log.warn("RAG semantic vector retrieval skipped due to embedding/query error: {}", ex.getMessage());
        }

        List<RagVectorJdbcRepository.RetrievedChunkRow> keywordRows = List.of();
        try {
            keywordRows = vectorJdbcRepository.findTopKeywordChunks(
                    enrichedQuery,
                    domainId,
                    topicId,
                    candidatePool
            );
            if (keywordRows.isEmpty() && topicId != null) {
                keywordRows = vectorJdbcRepository.findTopKeywordChunks(
                        enrichedQuery,
                        domainId,
                        null,
                        candidatePool
                );
            }
            if (!semanticRows.isEmpty() && keywordRows.size() > DEFAULT_TOP_K) {
                keywordRows = keywordRows.stream()
                        .filter(row -> row.similarity() >= 0.15)
                        .toList();
            }
        } catch (Exception ex) {
            log.warn("RAG keyword retrieval skipped due to query error: {}", ex.getMessage());
        }

        List<RagVectorJdbcRepository.RetrievedChunkRow> rows = mergeWithReciprocalRankFusion(
                semanticRows,
                keywordRows,
                DEFAULT_TOP_K
        );
        if (rows.isEmpty()) {
            return RagRetrievalContext.empty();
        }

        Map<String, RagCitationDto> sourceMap = new LinkedHashMap<>();
        StringBuilder contextBuilder = new StringBuilder();
        int totalChars = 0;

        for (int i = 0; i < rows.size(); i++) {
            RagVectorJdbcRepository.RetrievedChunkRow row = rows.get(i);
            String sourceId = "SRC-" + (i + 1);
            String snippet = row.content().length() > 260
                    ? row.content().substring(0, 260).trim() + "..."
                    : row.content().trim();
            double roundedSimilarity = Math.round(row.similarity() * 1000.0) / 1000.0;

            sourceMap.put(sourceId, new RagCitationDto(
                    sourceId,
                    row.documentId(),
                    row.documentTitle(),
                    row.chunkIndex(),
                    snippet,
                    roundedSimilarity
            ));

            String block = "[" + sourceId + ": " + row.documentTitle() + " (Chunk #" + row.chunkIndex() + ")]\n"
                    + row.content() + "\n\n";
            if (totalChars + block.length() > MAX_CONTEXT_CHARS) {
                break;
            }
            contextBuilder.append(block);
            totalChars += block.length();
        }

        return new RagRetrievalContext(contextBuilder.toString().trim(), sourceMap);
    }

    /**
     * Merges semantic vector candidates and PostgreSQL full-text keyword candidates using
     * Reciprocal Rank Fusion (score = sum(1 / (60 + rank))).
     */
    public static List<RagVectorJdbcRepository.RetrievedChunkRow> mergeWithReciprocalRankFusion(
            List<RagVectorJdbcRepository.RetrievedChunkRow> semanticRows,
            List<RagVectorJdbcRepository.RetrievedChunkRow> keywordRows,
            int topK
    ) {
        Map<UUID, RrfAccumulator> byChunkId = new LinkedHashMap<>();

        if (semanticRows != null) {
            for (int i = 0; i < semanticRows.size(); i++) {
                RagVectorJdbcRepository.RetrievedChunkRow row = semanticRows.get(i);
                double rrfDelta = 1.0 / (RRF_K + (i + 1));
                byChunkId.compute(row.chunkId(), (id, existing) -> {
                    if (existing == null) {
                        return new RrfAccumulator(row, rrfDelta, row.similarity());
                    }
                    return new RrfAccumulator(
                            row,
                            existing.rrfScore + rrfDelta,
                            Math.max(existing.displaySimilarity, row.similarity())
                    );
                });
            }
        }

        if (keywordRows != null) {
            for (int i = 0; i < keywordRows.size(); i++) {
                RagVectorJdbcRepository.RetrievedChunkRow row = keywordRows.get(i);
                double rrfDelta = 1.0 / (RRF_K + (i + 1));
                byChunkId.compute(row.chunkId(), (id, existing) -> {
                    if (existing == null) {
                        return new RrfAccumulator(row, rrfDelta, row.similarity());
                    }
                    // Preserve vector similarity for badge clarity when available alongside keyword hit
                    return new RrfAccumulator(
                            existing.row,
                            existing.rrfScore + rrfDelta,
                            existing.displaySimilarity
                    );
                });
            }
        }

        return byChunkId.values().stream()
                .sorted(Comparator
                        .comparingDouble((RrfAccumulator acc) -> acc.rrfScore).reversed()
                        .thenComparing(Comparator.comparingDouble((RrfAccumulator acc) -> acc.displaySimilarity).reversed()))
                .limit(Math.max(1, topK))
                .map(acc -> new RagVectorJdbcRepository.RetrievedChunkRow(
                        acc.row.chunkId(),
                        acc.row.documentId(),
                        acc.row.documentTitle(),
                        acc.row.chunkIndex(),
                        acc.row.content(),
                        acc.displaySimilarity
                ))
                .toList();
    }

    private record RrfAccumulator(
            RagVectorJdbcRepository.RetrievedChunkRow row,
            double rrfScore,
            double displaySimilarity
    ) {
    }

    /**
     * Strictly verifies model-returned citedSourceIds against the retrieved source map
     * injected into this request, discarding any hallucinated or unknown citation IDs.
     */
    public List<RagCitationDto> filterVerifiedCitations(
            List<String> returnedSourceIds,
            RagRetrievalContext context
    ) {
        if (returnedSourceIds == null || returnedSourceIds.isEmpty() || context == null || context.sourcesById().isEmpty()) {
            return List.of();
        }

        Map<String, RagCitationDto> verified = new LinkedHashMap<>();
        for (String rawId : returnedSourceIds) {
            if (!StringUtils.hasText(rawId)) {
                continue;
            }
            String normalized = rawId.trim().toUpperCase(Locale.ROOT);
            RagCitationDto match = context.sourcesById().get(normalized);
            if (match != null) {
                verified.putIfAbsent(match.sourceId(), match);
            }
        }
        return new ArrayList<>(verified.values());
    }

    public record RagRetrievalContext(String formattedSourcesBlock, Map<String, RagCitationDto> sourcesById) {
        public static RagRetrievalContext empty() {
            return new RagRetrievalContext("", Map.of());
        }

        public boolean hasSources() {
            return StringUtils.hasText(formattedSourcesBlock) && !sourcesById.isEmpty();
        }
    }
}
