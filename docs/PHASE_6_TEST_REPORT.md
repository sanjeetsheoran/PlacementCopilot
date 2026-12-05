# PlacementCopilot — Phase 6 Verification & Test Report

> **Execution Phase**: Phase 6 (Original Roadmap Phase 8 — RAG Knowledge Pipeline with `pgvector`)  
> **Date**: 2026-12-02  
> **Java Version**: `21.0.10` (`<release>21</release>`)  
> **Vector Store**: PostgreSQL `16.15` (`pgvector/pgvector:pg16`) with HNSW (`vector_cosine_ops`)  
> **Docker Engine**: Running (`pgvector/pgvector:pg16` ephemeral verification container)

---

## 1. Executed Post-Edit Verification Summary

All automated checks below were executed **after the final code edit**:

| Suite / Check | Command Executed | Scope & Environment | Result |
| :--- | :--- | :--- | :--- |
| **Backend Unit & MockMvc Suite + Live `pgvector` HNSW Verification on PostgreSQL 16** | Ephemeral `pgvector/pgvector:pg16` on port `5433` + `infrastructure/postgres/init.sql` + `.\mvnw.cmd test` + `psql` `pg_indexes` query | Flyway `V1`–`V8` natively on PostgreSQL `16.15`, Hibernate `ddl-auto=validate`, `idx_knowledge_chunks_embedding_hnsw` (`USING hnsw (embedding vector_cosine_ops)`), real `<=>` cosine distance queries + Phase 1–6 tests | **PASSED** (`31/31` tests passed, `0` failures, `0` errors, `0` skipped) |
| **Backend Full Package & Tests on H2** | `$env:JAVA_HOME="C:\Program Files\Java\jdk-21.0.10"; cd backend; .\mvnw.cmd package` | JUnit 5 + Mockito + `MockRestServiceServer` + Spring Boot `3.5.16` + MockMvc + H2 `2.3` (`MODE=PostgreSQL`) + executable JAR packaging | **PASSED** (`31/31` tests passed, `0` failures, `0` errors, `0` skipped; `BUILD SUCCESS`) |
| **Frontend TypeScript Check** | `cd frontend; npm run typecheck` | `tsc --noEmit` across `frontend/src` | **PASSED** (`0` errors) |
| **Frontend Component & Flow Tests** | `cd frontend; npm test -- --run` | Vitest + React Testing Library + jsdom (fetch mocked at network boundary across Phase 1–6 flows) | **PASSED** (`15/15` tests passed across `6` test files, `0` skipped) |
| **Frontend Production Build** | `cd frontend; npm run build` | `tsc -b && vite build` | **PASSED** (`dist/` built in `14.65s`) |

---

## 2. Live PostgreSQL 16 (`pgvector`) Verification Details

- **Database**: Launched ephemeral Docker container `pc-pg16-phase6` (`pgvector/pgvector:pg16`, PostgreSQL `16.15`) on host port `5433` mounted with `infrastructure/postgres/init.sql` (`CREATE EXTENSION IF NOT EXISTS vector;`), removed immediately via `docker rm -f pc-pg16-phase6` in `finally`.
- **Verified Indexes on `public.knowledge_chunks`** via `psql`:
  - `knowledge_chunks_pkey` (`btree (id)`)
  - `uq_knowledge_chunks_doc_idx` (`UNIQUE btree (document_id, chunk_index)`)
  - `idx_knowledge_chunks_doc` (`btree (document_id, chunk_index)`)
  - `idx_knowledge_chunks_domain` (`btree (domain_id)`)
  - `idx_knowledge_chunks_topic` (`btree (topic_id)`)
  - `idx_knowledge_chunks_embedding_hnsw` (`USING hnsw (embedding vector_cosine_ops)`)
- **Verified Runtime**:
  - Flyway `V1`–`V8` migrated cleanly on PostgreSQL `16.15`.
  - Hibernate `ddl-auto: validate` passed across all 30+ entities including `KnowledgeDocument` and `KnowledgeChunk`.
  - `Phase6RagIntegrationTest` executed real `VECTOR(768)` inserts (`CAST(:embedding AS vector)`) and `<=>` cosine similarity queries filtered by `domain_id` and `topic_id`.

---

## 3. Phase 6 Test Coverage Breakdown

### Backend Tests (`31/31` Total)
- **Phase 1–5 Preserved (`26` tests)**:
  - Phase 1 (`10`): `AuthAndProfileIntegrationTest` (`2`), `AuthServiceUnitTest` (`3`), `JwtServiceUnitTest` (`2`), `SecurityComponentsUnitTest` (`3`).
  - Phase 2 (`5`): `Phase2DomainSyllabusRoadmapIntegrationTest` (`2`), `ProgressReadinessMathUnitTest` (`3`).
  - Phase 3 (`3`): `Phase3ProductivityIntegrationTest` (`1`), `ProductivityStreakUnitTest` (`2`).
  - Phase 4 (`4`): `GeminiGatewayAndValidationUnitTest` (`3`), `Phase4AiIntegrationTest` (`1`).
  - Phase 5 (`4`): `ResumeFileValidationAndStorageUnitTest` (`3`), `Phase5ResumeIntegrationTest` (`1`).
- **Phase 6 Added (`5` tests)**:
  - `RagChunkerAndCitationUnitTest` (`4` unit tests):
    1. `chunkerProducesOverlappingChunksWithMonotonicIndexes`: Verifies paragraph/sentence-aware chunk boundaries, monotonic indexes, overlap preservation, and token/char estimates.
    2. `gatewayGenerates768dEmbeddingAndRejectsDimensionMismatch`: Tests Gemini `:embedContent` (`x-goog-api-key` + `outputDimensionality: 768`) via `MockRestServiceServer` and enforces `502 AI_INVALID_RESPONSE` on wrong vector length.
    3. `retrievalServiceFiltersHallucinatedCitations`: Asserts fabricated citation IDs (`SRC-99-HALLUCINATED`) are discarded while valid IDs (`SRC-1`, `SRC-2`) are preserved.
    4. `ingestionSkipsDuplicateChecksumWithoutCallingEmbeddingApi`: Asserts matching `sha256_checksum` skips embedding calls (`duplicateSkipped = true`).
  - `Phase6RagIntegrationTest` (`1` end-to-end MockMvc + `pgvector` integration test):
    - Rejects unauthenticated (`401`) and `ROLE_STUDENT` (`403`) requests on `/api/v1/admin/rag/documents**`.
    - Ingests SQL text guide (`201 Created`) and OOP Markdown upload (`201 Created`) as `ROLE_ADMIN`.
    - Verifies SHA-256 duplicate ingestion returns `200 OK` (`duplicateSkipped = true`) with zero extra `generateEmbedding` calls.
    - Runs `StudyAssistantService` and `QuestionGeneratorService` with `includeRagContext = true`, verifies `<rag_sources>` contains only domain/topic-filtered high-similarity chunks, and asserts hallucinated IDs (`SRC-99-HALLUCINATED`, `SRC-FAKE`) are stripped from both live replies and persisted `ai_messages`.
    - Verifies Admin document deletion (`204 No Content`) and `audit_logs` records (`INGEST_RAG_DOCUMENT` & `DELETE_RAG_DOCUMENT`).

### Frontend Tests (`15/15` Total)
- **Phase 1–5 Preserved (`13` tests)**: `authFlows.test.tsx` (`5`), `phase2Flows.test.tsx` (`4`), `phase3Productivity.test.tsx` (`2`), `phase4Ai.test.tsx` (`1`), `phase5Resumes.test.tsx` (`1`).
- **Phase 6 Added (`2` flow tests)** in `src/test/phase6Rag.test.tsx`:
  1. `renders verified Study Assistant citation badges and expands chunk snippets`
  2. `allows ADMIN to ingest and list RAG knowledge documents on /admin/knowledge`

---

## 4. Exact Verification Commands (Windows PowerShell)

```powershell
# 1. Backend tests & executable JAR packaging (H2 MODE=PostgreSQL)
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
cd backend
.\mvnw.cmd package

# 2. Backend live PostgreSQL 16 (pgvector) verification + HNSW index inspection
docker run -d --name pc-pg16-phase6 -p 5433:5432 `
  -e POSTGRES_DB=placementcopilot `
  -e POSTGRES_USER=placementcopilot `
  -e POSTGRES_PASSWORD=placementcopilot_dev_pw `
  -v "${PWD}\infrastructure\postgres\init.sql:/docker-entrypoint-initdb.d/01-init.sql:ro" `
  pgvector/pgvector:pg16
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:5433/placementcopilot"
$env:SPRING_DATASOURCE_USERNAME = "placementcopilot"
$env:SPRING_DATASOURCE_PASSWORD = "placementcopilot_dev_pw"
$env:SPRING_DATASOURCE_DRIVER_CLASS_NAME = "org.postgresql.Driver"
pushd backend
.\mvnw.cmd test
popd
docker exec pc-pg16-phase6 psql -U placementcopilot -d placementcopilot -c "SELECT indexname, indexdef FROM pg_indexes WHERE tablename = 'knowledge_chunks';"
docker rm -f pc-pg16-phase6

# 3. Frontend verification
cd frontend
npm run typecheck
npm test -- --run
npm run build
```
