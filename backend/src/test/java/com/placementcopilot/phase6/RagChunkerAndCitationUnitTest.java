package com.placementcopilot.phase6;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementcopilot.admin.service.AuditLogService;
import com.placementcopilot.ai.config.AiProperties;
import com.placementcopilot.ai.core.GeminiGatewayClient;
import com.placementcopilot.ai.entity.AiConfig;
import com.placementcopilot.ai.exception.AiProviderException;
import com.placementcopilot.ai.rag.dto.IngestKnowledgeTextRequest;
import com.placementcopilot.ai.rag.dto.KnowledgeDocumentDto;
import com.placementcopilot.ai.rag.dto.RagCitationDto;
import com.placementcopilot.ai.rag.entity.KnowledgeDocument;
import com.placementcopilot.ai.rag.repository.KnowledgeDocumentRepository;
import com.placementcopilot.ai.rag.repository.RagVectorJdbcRepository;
import com.placementcopilot.ai.rag.service.RagChunker;
import com.placementcopilot.ai.rag.service.RagEmbeddingService;
import com.placementcopilot.ai.rag.service.RagIngestionService;
import com.placementcopilot.ai.rag.service.RagRetrievalService;
import com.placementcopilot.domain.service.DomainCatalogService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;

class RagChunkerAndCitationUnitTest {

    @Test
    void chunkerProducesOverlappingChunksWithMonotonicIndexes() {
        RagChunker chunker = new RagChunker();
        String paragraph = "B-Tree indexes keep keys sorted and support O(log N) lookups, range scans, and ORDER BY optimization. ";
        StringBuilder doc = new StringBuilder();
        for (int i = 0; i < 12; i++) {
            doc.append("Section ").append(i + 1).append(": ").append(paragraph).append("\n\n");
        }

        List<RagChunker.TextChunk> chunks = chunker.chunkText(doc.toString(), 400, 80);
        assertThat(chunks.size()).isGreaterThanOrEqualTo(3);
        for (int i = 0; i < chunks.size(); i++) {
            assertThat(chunks.get(i).chunkIndex()).isEqualTo(i);
            assertThat(chunks.get(i).charCount()).isEqualTo(chunks.get(i).content().length());
            assertThat(chunks.get(i).tokenEstimate()).isGreaterThan(0);
        }

        // Verify overlap exists between adjacent chunk tail and head
        String tailOfFirst = chunks.get(0).content().substring(Math.max(0, chunks.get(0).content().length() - 30));
        assertThat(chunks.get(1).content()).contains(tailOfFirst.trim());
    }

    @Test
    void gatewayGenerates768dEmbeddingAndRejectsDimensionMismatch() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        AiProperties props = new AiProperties();
        props.setGeminiApiKey("secret-embed-key");
        props.setBaseUrl("https://generativelanguage.googleapis.com");
        props.setRetryBaseDelayMs(0L);

        RestClient.Builder builder = RestClient.builder().baseUrl(props.getBaseUrl());
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiGatewayClient client = new GeminiGatewayClient(builder.build(), props, mapper);

        AiConfig embedCfg = new AiConfig();
        embedCfg.setFeatureKey("EMBEDDING");
        embedCfg.setModelName("text-embedding-004");
        embedCfg.setEnabled(true);

        List<Double> values768 = new ArrayList<>(768);
        for (int i = 0; i < 768; i++) {
            values768.add(i == 0 ? 1.0 : 0.0);
        }
        String validJson = mapper.writeValueAsString(Map.of("embedding", Map.of("values", values768)));

        server.expect(times(1), requestTo("https://generativelanguage.googleapis.com/v1beta/models/text-embedding-004:embedContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "secret-embed-key"))
                .andRespond(withSuccess(validJson, MediaType.APPLICATION_JSON));

        float[] vec = client.generateEmbedding(embedCfg, "Explain PostgreSQL HNSW", 768);
        assertThat(vec).hasSize(768);
        assertThat(vec[0]).isEqualTo(1.0f);
        server.verify();

        // Dimension mismatch (128 != 768) -> 502 AI_INVALID_RESPONSE
        server.reset();
        String badJson = mapper.writeValueAsString(Map.of("embedding", Map.of("values", values768.subList(0, 128))));
        server.expect(times(1), requestTo("https://generativelanguage.googleapis.com/v1beta/models/text-embedding-004:embedContent"))
                .andRespond(withSuccess(badJson, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.generateEmbedding(embedCfg, "bad", 768))
                .isInstanceOf(AiProviderException.class)
                .satisfies(ex -> assertThat(((AiProviderException) ex).getErrorCode()).isEqualTo("AI_INVALID_RESPONSE"));
        server.verify();
    }

    @Test
    void retrievalServiceFiltersHallucinatedCitations() {
        RagRetrievalService retrieval = new RagRetrievalService(
                mock(KnowledgeDocumentRepository.class),
                mock(RagEmbeddingService.class),
                mock(RagVectorJdbcRepository.class)
        );

        UUID docId = UUID.randomUUID();
        Map<String, RagCitationDto> sourceMap = new LinkedHashMap<>();
        sourceMap.put("SRC-1", new RagCitationDto("SRC-1", docId, "SQL Indexing Guide", 0, "B-Tree snippet", 0.94));
        sourceMap.put("SRC-2", new RagCitationDto("SRC-2", docId, "SQL Indexing Guide", 1, "Composite key snippet", 0.88));
        RagRetrievalService.RagRetrievalContext ctx = new RagRetrievalService.RagRetrievalContext("ctx", sourceMap);

        List<RagCitationDto> verified = retrieval.filterVerifiedCitations(
                List.of("SRC-1", "SRC-99-HALLUCINATED", " src-2 ", "SRC-1"),
                ctx
        );

        assertThat(verified).hasSize(2);
        assertThat(verified.get(0).sourceId()).isEqualTo("SRC-1");
        assertThat(verified.get(1).sourceId()).isEqualTo("SRC-2");
    }

    @Test
    void ingestionSkipsDuplicateSha256WithoutCallingEmbeddingApi() {
        KnowledgeDocumentRepository docRepo = mock(KnowledgeDocumentRepository.class);
        RagEmbeddingService embeddingService = mock(RagEmbeddingService.class);
        TransactionTemplate txTemplate = mock(TransactionTemplate.class);
        when(txTemplate.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> cb = inv.getArgument(0);
            return cb.doInTransaction(mock(TransactionStatus.class));
        });

        KnowledgeDocument existing = new KnowledgeDocument();
        existing.setId(UUID.randomUUID());
        existing.setTitle("Existing Notes");
        existing.setSourceType(KnowledgeDocument.SOURCE_MARKDOWN);
        existing.setSha256Checksum("abc");
        existing.setChunkCount(2);
        existing.setStatus(KnowledgeDocument.STATUS_INDEXED);

        when(docRepo.findBySha256Checksum(any())).thenReturn(Optional.of(existing));

        RagIngestionService ingestion = new RagIngestionService(
                docRepo,
                mock(RagVectorJdbcRepository.class),
                mock(DomainCatalogService.class),
                new RagChunker(),
                embeddingService,
                mock(AuditLogService.class),
                txTemplate
        );

        KnowledgeDocumentDto dto = ingestion.ingestText(
                UUID.randomUUID(),
                new IngestKnowledgeTextRequest("Existing Notes", "MARKDOWN", "Normalized markdown knowledge text block for deduplication", null, null),
                "127.0.0.1"
        );

        assertThat(dto.duplicateSkipped()).isTrue();
        assertThat(dto.id()).isEqualTo(existing.getId());
        verify(embeddingService, never()).embed(any(), any());
    }
}
