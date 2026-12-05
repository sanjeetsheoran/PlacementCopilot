# PlacementCopilot — Phase 6 Implementation Documentation

> **Execution Phase**: Phase 6 (Original Roadmap Phase 8 — RAG Knowledge Pipeline with `pgvector`)  
> **Date**: 2026-12-02  
> **Migration**: `V8__rag_pgvector_tables.sql`  
> **Base Blueprint**: `docs/architecture/AI_ARCHITECTURE.md`, `docs/architecture/DEVELOPMENT_ROADMAP.md`, `docs/database/DATABASE_DESIGN.md`, `docs/api/API_SPECIFICATION.md`

---

## 1. Preserved Phase 1–5 Boundaries

- Zero existing migrations (`V1`–`V7`) or unrelated working services from Phases 1–5 (`auth`, `user`, `domain`, `roadmap`, `progress`, `admin` syllabus/audit, `productivity`, `resume`) were broken.
- Extended existing Phase 4 services (`GeminiGatewayClient`, `StudyAssistantService`, `QuestionGeneratorService`, `AiDtoMapper`) cleanly with backward-compatible fields so all Phase 1–5 tests continue passing unchanged.

---

## 2. Database Schema & `pgvector` HNSW Indexing (`V8__rag_pgvector_tables.sql`)

Created `backend/src/main/resources/db/migration/V8__rag_pgvector_tables.sql` with native PostgreSQL `pgvector` DDL (`vector` extension enabled by `infrastructure/postgres/init.sql`):

1. **`knowledge_documents`** (`com.placementcopilot.ai.rag.entity.KnowledgeDocument`):
   - Stores `id` (`UUID`), `title`, `source_type` (`PDF` | `MARKDOWN` | `SYLLABUS`), unique `sha256_checksum` (`uq_knowledge_documents_checksum`), nullable `domain_id` & `topic_id` (`ON DELETE SET NULL`), `chunk_count`, `status` (`PENDING` | `INDEXED` | `FAILED`), `uploaded_by` (`ON DELETE SET NULL`), timestamps, and composite index `idx_knowledge_docs_domain_topic`.
2. **`knowledge_chunks`** (`com.placementcopilot.ai.rag.entity.KnowledgeChunk` + `RagVectorJdbcRepository`):
   - Stores `id` (`UUID`), `document_id` (FK → `knowledge_documents(id) ON DELETE CASCADE`), `chunk_index` (unique per `document_id`), `content`, `token_estimate`, `char_count`, `domain_id`, `topic_id`, `embedding VECTOR(768)`, timestamps.
   - Indexes: `idx_knowledge_chunks_doc`, `idx_knowledge_chunks_domain`, `idx_knowledge_chunks_topic`, and `idx_knowledge_chunks_embedding_hnsw` (`USING hnsw (embedding vector_cosine_ops)`).
- **H2 vs PostgreSQL Validation Compatibility**:
  - `KnowledgeChunk` omits the native `vector(768)` JPA attribute while mapping all standard relational columns cleanly for Hibernate `ddl-auto=validate`; `RagVectorJdbcRepository` handles parameterized vector inserts (`CAST(:embedding AS vector)`) and cosine distance queries (`1.0 - (c.embedding <=> CAST(:queryVector AS vector))`) on PostgreSQL 16 while falling back to deterministic Java cosine similarity on H2.
  - Test-classpath [TestFlywayConfig.java](file:///c:/Users/Sanjeet%20Sheoran/Desktop/guideplace/backend/src/test/java/com/placementcopilot/config/TestFlywayConfig.java) runs `V1`–`V8` natively against PostgreSQL 16 while provisioning an H2-compatible `knowledge_documents`/`knowledge_chunks` schema for H2-only test runs.

---

## 3. Backend RAG Pipeline (`com.placementcopilot.ai.rag`)

1. **Gemini 768-d Embeddings (`GeminiGatewayClient.generateEmbedding` & `RagEmbeddingService`)**:
   - Calls `POST /v1beta/models/{model}:embedContent` with `outputDimensionality: 768`, `x-goog-api-key` header, bounded retries on `429`/`5xx`/timeouts, strict 768-dimension verification (`502 AI_INVALID_RESPONSE`), and `EMBEDDING` usage logging in `ai_usage_logs`.
2. **Document Ingestion & Sliding-Window Chunking (`RagChunker`, `RagIngestionService`, `AdminRagController`)**:
   - Extracts PDF text via Apache PDFBox (`Loader.loadPDF` / `PDFTextStripper`) or Markdown/text content, normalizes text, computes `SHA-256` checksum, and idempotently skips duplicate already-indexed documents (`duplicateSkipped = true`, zero redundant Gemini calls).
   - Splits content via paragraph/sentence-aware sliding window (`DEFAULT_MAX_CHARS = 1800`, `DEFAULT_OVERLAP_CHARS = 300`).
   - Admin endpoints under `@PreAuthorize("hasRole('ADMIN')")` (`/api/v1/admin/rag`):
     - `POST /documents/upload` (multipart PDF / `.md` / `.txt`)
     - `POST /documents` (`MARKDOWN` / `SYLLABUS` JSON)
     - `GET /documents`
     - `DELETE /documents/{documentId}` (cascades chunks + records `INGEST_RAG_DOCUMENT` / `DELETE_RAG_DOCUMENT` in `audit_logs`).
3. **Metadata-Filtered Retrieval & Anti-Hallucination Citation Filter (`RagRetrievalService`)**:
   - Embeds query and retrieves top-K (`5`) chunks above `0.65` cosine similarity filtered by optional `domainId` and `topicId`.
   - Injects `<rag_sources>` numbered blocks (`[SRC-1] ...`) into `StudyAssistantService` and `QuestionGeneratorService` prompts.
   - `filterVerifiedCitations` cross-checks Gemini's `citedSourceIds` strictly against the exact retrieved source IDs sent in that prompt, stripping fabricated IDs before saving `RagCitationDto` entries into `ai_messages.citations_json` and returning `verifiedCitations`.

---

## 4. Frontend Citation Badges & Admin Knowledge Base (`frontend/src/`)

- **Types & API Client**: Added `RagCitationDto`, `KnowledgeDocumentDto`, `verifiedCitations` on `AiMessageDto` / `StudyAssistantReplyDto` / `GeneratedQuestionsDto` in `types/api.ts`, and `adminRagApi.ts`.
- **Study Assistant & Practice Generator (`StudyAssistantView.tsx`, `PracticeGeneratorView.tsx`)**:
  - Enabled "Use Knowledge Base (RAG)" toggle (`includeRagContext`, default checked) in `StudyAssistantView.tsx` and rendered verified citation pills (`[SRC-1] Title · #chunk (similarity%)`) with clickable snippet expansion.
  - Added verified source badge display in `PracticeGeneratorView.tsx`.
- **Admin Knowledge Base (`AdminKnowledgePage.tsx`)**:
  - Mounted at `/admin/knowledge` in `router.tsx` and linked as `Knowledge Base (RAG)` in `AppShell.tsx` admin sidebar/drawer for uploading PDF/Markdown files, indexing Markdown/Syllabus notes with domain/topic tags, viewing indexed chunk counts/checksums, and deleting documents.
