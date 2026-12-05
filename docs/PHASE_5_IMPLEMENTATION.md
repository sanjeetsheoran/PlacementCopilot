# PlacementCopilot — Phase 5 Implementation Documentation

> **Execution Phase**: Phase 5 (Original Roadmap Phase 7 — Resume Storage, ATS Analyzer & Resume-JD Matching)  
> **Date**: 2026-12-02  
> **Migration**: `V7__resumes_and_analyses.sql`  
> **Base Blueprint**: `docs/architecture/DEVELOPMENT_ROADMAP.md`, `docs/database/DATABASE_DESIGN.md`, `docs/api/API_SPECIFICATION.md`, `docs/architecture/SECURITY_DESIGN.md`

---

## 1. Preserved Phase 1–4 Boundaries

- Zero files or migrations (`V1`–`V6`) from Phase 1 (`auth`, `user`), Phase 2 (`domain`, `roadmap`, `progress`, `admin`), or Phase 3 (`productivity`) were modified.
- Phase 5 directly reuses Phase 4's AI core (`AiExecutionService`, `AiConfigService` with seeded `RESUME_ANALYZER` & `JD_MATCHER` configs, `StructuredOutputValidator`, `AiUsageLogService`) by adding the two new prompt templates (`resume-analyzer-v1.txt`, `jd-matcher-v1.txt`) to `PromptTemplateRegistry` and OpenAPI JSON schemas to `GeminiResponseSchemas`.

---

## 2. Database Schema & Dependencies

- **Added Maven Dependencies (`backend/pom.xml`)**:
  - `org.apache.pdfbox:pdfbox:3.0.4` (`Loader.loadPDF` + `PDFTextStripper`)
  - `org.apache.poi:poi-ooxml:5.4.0` (`XWPFDocument` + `XWPFWordExtractor`)
- **Storage & Multipart Configuration (`application.yml`, `.env.example`, `.gitignore`)**:
  - `spring.servlet.multipart.max-file-size: 10MB` / `max-request-size: 12MB` (container boundary so service enforces exact `5 MB` limit cleanly, with `ResumeExceptionHandler` returning `413 FILE_TOO_LARGE` above multipart limit).
  - `app.storage.root=${FILE_STORAGE_ROOT:./data/resumes}` (excluded from Git via `data/` in `.gitignore`; overridden to `${java.io.tmpdir}/placementcopilot-test-resumes` in `application-test.yml`).
- **Migration `V7__resumes_and_analyses.sql`**:
  - **`resumes`**: `id`, `user_id` (`ON DELETE CASCADE`), `original_filename`, unique `storage_key`, `content_type`, `file_size_bytes > 0`, `sha256_hash`, `extracted_text`, `is_primary`, audit timestamps, and index `idx_resumes_user`.
  - **`resume_analyses`**: `id`, `user_id` (`ON DELETE CASCADE`), `resume_id` (`ON DELETE CASCADE`), `analysis_type` (`GENERAL_REVIEW` | `JD_MATCH`), `target_role`, `company_name`, `job_description_text`, `overall_score` (`0..100`), `match_percentage` (`0..100` nullable), `structured_result_json`, `model_used`, and index `idx_resume_analyses_user_resume`.
  - Passes `spring.jpa.hibernate.ddl-auto=validate` on both PostgreSQL 16.15 and H2 2.3.

---

## 3. Secure Storage, Magic-Byte Validation & Text Extraction

- **`FileStorageProperties` & `LocalFileStorageService` (`com.placementcopilot.common.storage`)**:
  - Ignores client filenames on disk and generates UUID storage keys strictly under `resumes/{userId}/{uuid}.{ext}`.
  - Rejects `..`, `\`, or `\0` sequences and enforces normalized `Path.startsWith(...)` canonicalization (`400 INVALID_STORAGE_PATH`), making path traversal impossible.
- **`ResumeFileProcessor` (`com.placementcopilot.resume.service`)**:
  - Rejects empty files (`400 EMPTY_FILE`) and files `> 5 MB` (`400 FILE_TOO_LARGE`).
  - Validates magic bytes rather than trusting MIME/extension headers:
    - PDF must begin with `%PDF-` (`0x25 0x50 0x44 0x46 0x2D`) and parse cleanly with PDFBox `Loader.loadPDF` (rejects encrypted or corrupted PDFs).
    - DOCX must begin with ZIP PK header (`0x50 0x4B 0x03 0x04`) and open cleanly as an Apache POI `XWPFDocument` (rejects spoofed plain ZIP/EXE files with `400 INVALID_FILE_TYPE`).
  - Strips directory prefixes from `originalFilename`, computes `SHA-256` hash, normalizes extracted text, and rejects scanned/blank documents containing zero selectable text (`400 EMPTY_RESUME_TEXT`).

---

## 4. Resume CRUD, ATS Analyzer & JD Matcher (`com.placementcopilot.resume`)

- **`ResumeService`**:
  - Automatically promotes the first uploaded resume to `primary = true` (or swaps atomically when requested), allows `PATCH /api/v1/resumes/{resumeId}/primary`, safely deletes both DB metadata and disk file (`DELETE /api/v1/resumes/{resumeId}`) while promoting the next newest resume if primary was deleted.
  - Enforces strict `findByIdAndUserId` repository ownership (`404 Not Found` on cross-user IDs).
  - Streams protected downloads with `Content-Disposition: attachment` and `X-Content-Type-Options: nosniff`.
- **`ResumeAiService`**:
  - Uses `TransactionTemplate` for short DB reads/writes around external Gemini calls (`AiExecutionService`).
  - **`RESUME_ANALYZER` (`POST /api/v1/resumes/{resumeId}/analyze`)**: Caps resume text at 25,000 chars, wraps untrusted resume blocks via `PromptTemplateRegistry`, evaluates ATS parsability & overall readiness (`0..100`), section scores, strengths/weaknesses, missing sections, recommended keywords, and bullet rewrites.
  - **`JD_MATCHER` (`POST /api/v1/resumes/{resumeId}/match-jd`)**: Compares resume evidence against JD requirements (`50..15000` chars) and live published syllabus topics (`DomainTopicRepository.findAllByVersionWithDomainAndTopic`), resolving returned `recommendedTopicSlugs` strictly against canonical `topics` IDs (discarding hallucinated slugs).
- **Endpoints (`ResumeController` — `/api/v1/resumes`, `@PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")`)**:
  - `POST /api/v1/resumes` (`201 Created`)
  - `GET /api/v1/resumes`
  - `GET /api/v1/resumes/{resumeId}`
  - `GET /api/v1/resumes/{resumeId}/download`
  - `PATCH /api/v1/resumes/{resumeId}/primary`
  - `DELETE /api/v1/resumes/{resumeId}` (`204 No Content`)
  - `POST /api/v1/resumes/{resumeId}/analyze` (`201 Created`)
  - `POST /api/v1/resumes/{resumeId}/match-jd` (`201 Created`)

---

## 5. Frontend Resume Workspace (`frontend/src/`)

- **Types, API & Validation**: `frontend/src/types/api.ts`, `frontend/src/features/resume/resumeApi.ts`, and `frontend/src/features/resume/resumeSchemas.ts`.
- **Workspace Components (`/app/resumes` + `/app/resume` redirect via `ResumesPage.tsx`)**:
  - `ResumeManagerPanel.tsx`: Drag-and-drop / file picker with 5 MB + `.pdf`/`.docx` pre-check, Primary badge, Set Primary, authenticated blob Download, and Delete actions.
  - `AtsAnalyzerView.tsx`: Optional target role input, ATS & overall score bars, section feedback breakdown, strengths, weaknesses, recommended keywords, and bullet rewrite cards.
  - `JdMatcherView.tsx`: Target role/company + JD form (`50..15000` chars), match percentage progress bar, matched vs missing skill pills, tailored bullet/action plan, and clickable **Recommended Syllabus Modules** linking to `/app/roadmap/topics/:topicId`.
- **Navigation Integration**: Wired in `router.tsx`, `AppShell.tsx` (`Resume & JD Match`), and `WorkspaceHomePage.tsx`.
