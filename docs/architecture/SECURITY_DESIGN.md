# PlacementCopilot — Security Design

> **Authentication**: Stateless JWT Access Tokens + Stateful Rotating Refresh Tokens  
> **Password Hashing**: BCrypt (`BCryptPasswordEncoder`, strength 12)  
> **Authorization**: Spring Security RBAC (`ROLE_STUDENT`, `ROLE_ADMIN`) + Strict Ownership Checks  

---

## 1. JWT Authentication Architecture

### 1.1 Access Token Design
- **Algorithm**: `HS256` (256-bit+ secret loaded exclusively via `JWT_SECRET` environment variable; startup fails fast if missing or `< 32` bytes in non-test profiles).
- **TTL**: Short-lived (`15 minutes` default, configurable via `APP_JWT_ACCESS_EXPIRY_SECONDS`).
- **Claims**:
  - `sub`: `user.id` (UUID)
  - `email`: user email
  - `roles`: `["ROLE_STUDENT"]` or `["ROLE_ADMIN"]`
  - `jti`: unique token UUID (used for Redis logout revocation)
  - `iat`, `exp`, `iss`: `"placementcopilot-api"`
- **Filter Pipeline**:
  1. Extract `Authorization: Bearer <token>`.
  2. Verify signature, issuer, and expiration.
  3. Check Redis blacklist (`jwt:blacklist:{jti}`). If present -> `401 TOKEN_REVOKED`.
  4. Verify user account `isActive` (cached short-term or checked via lightweight security lookup) so deactivated users are immediately blocked.
  5. Populate `SecurityContextHolder` with `AuthenticatedUserPrincipal(userId, email, authorities)`.

---

## 2. Refresh Token Lifecycle & Reuse Detection

- **Format**: Cryptographically random 256-bit opaque string (`SecureRandom`), **never** stored in plaintext in PostgreSQL—only its `SHA-256` hash (`token_hash`) is persisted in `refresh_tokens`.
- **TTL**: `7 days` (configurable).
- **Token Rotation**:
  1. On `POST /api/v1/auth/refresh`, backend hashes incoming token and looks up `refresh_tokens`.
  2. If `revoked_at IS NOT NULL` (a previously rotated token is replayed — indicating theft):
     - **Compromise Response**: Immediately revoke **all** tokens sharing the same `family_id` and return `401 TOKEN_REVOKED`.
  3. If valid and unexpired:
     - Mark old token `revoked_at = NOW()`, generate a new token in the same `family_id`, link `replaced_by_token_id`, and issue a fresh JWT access token + new refresh token.
- **Logout (`POST /api/v1/auth/logout`)**:
  - Revokes the submitted refresh token (or token family) AND writes `jwt:blacklist:{jti}` to Redis with TTL equal to the remaining access token lifetime.

---

## 3. Role-Based Authorization (RBAC) & Endpoint Security

### 3.1 Role Matrix
| Route Pattern | Allowed Roles | Additional Checks |
| :--- | :--- | :--- |
| `/api/v1/auth/register`, `/login`, `/refresh` | Public (`permitAll`) | IP-based Redis rate limit |
| `/v3/api-docs/**`, `/swagger-ui/**` | Public in `dev`, `ROLE_ADMIN` or disabled in `prod` | Environment-controlled |
| `/actuator/health` | Public (minimal status only; details hidden) | No sensitive env exposure |
| `/api/v1/admin/**` | `ROLE_ADMIN` | `@PreAuthorize("hasRole('ADMIN')")` + URL rule + Audit Log |
| `/api/v1/**` (all student/user routes) | Authenticated (`ROLE_STUDENT` or `ROLE_ADMIN`) | Strict resource ownership checks |

### 3.2 Method-Level Defense in Depth
- Global `SecurityFilterChain` locks down all routes (`anyRequest().authenticated()` by default).
- Controllers and Services enforce `@PreAuthorize` + explicit `SecurityUtils.getCurrentUserId()` ownership assertions.

---

## 4. Strict User Data Isolation (Zero IDOR)

A student **must never** view, modify, or infer another student's private data:
1. **No Client-Supplied `userId` Trust**: Student endpoints derive `userId` exclusively from `SecurityContextHolder` (never from request body or query params).
2. **Repository-Level Ownership Queries**: Every single-resource query for user-owned entities (`resumes`, `resume_analyses`, `applications`, `daily_goals`, `study_sessions`, `ai_sessions`, `ai_evaluations`, `notifications`) uses `findByIdAndUserId(id, currentUserId)`.
3. **Uniform `404` on Unauthorized Resource ID**: If a student requests `/api/v1/resumes/{otherUsersResumeId}`, return `404 RESOURCE_NOT_FOUND` (not `403`) to prevent resource existence enumeration.
4. **Admin Privacy Boundary**: Admin student management returns readiness/account status metrics, while private student AI chat transcripts and resume files remain isolated unless explicitly authorized by system policy.

---

## 5. Secure File Uploads (`resume` & future RAG docs)

1. **Extension + MIME + Magic-Byte Inspection**:
   - Accept only `.pdf` (`%PDF-` header bytes) and `.docx` (ZIP PK header + `word/document.xml` entry). Reject spoofed extensions.
2. **Size Limits**: Max `5 MB` per resume (`spring.servlet.multipart.max-file-size=5MB`).
3. **Path Traversal Prevention**: Never use `originalFilename` on disk. Generate a server UUID `storage_key` (e.g., `resumes/{userId}/{uuid}.pdf`) resolved against a canonicalized base directory (`Path.normalize().startsWith(rootDir)`).
4. **Safe Parsing**: Parse PDF/DOCX using Apache PDFBox / Apache POI with memory bounds and external entity / macro execution disabled; store extracted plain text cleanly sanitized before display or AI prompting.
5. **No Direct Public Static Serving**: Uploaded files are never served directly by Nginx/Spring static handlers; downloads go through authenticated ownership-verified endpoints with `Content-Disposition: attachment` and `X-Content-Type-Options: nosniff`.

---

## 6. AI API Key Protection & Prompt Security

- `GEMINI_API_KEY` is injected solely via backend environment variables (`${GEMINI_API_KEY}`) and never logged, serialized in error responses, or exposed to the frontend.
- Backend `RestClient` logs redact `x-goog-api-key` headers and query parameters.
- User-controlled strings (resume text, job descriptions, chat inputs) are isolated in tagged blocks (`<user_input>...</user_input>`) with length caps and structured output validation so prompt injection cannot break JSON contracts or exfiltrate system prompts.

---

## 7. Rate Limiting & CORS Configuration

### 7.1 Redis Rate Limiting Tiers
| Tier | Scope | Limit | Key |
| :--- | :--- | :--- | :--- |
| **Auth Brute-Force Guard** | `/api/v1/auth/login`, `/register`, `/refresh` | 10 req / min | `rl:auth:{clientIp}` |
| **AI Burst Guard** | `/api/v1/ai/**`, `/resumes/*/analyze`, `/match-jd` | 15 req / min | `rl:ai:burst:{userId}` |
| **AI Daily Feature Quota** | Per AI feature | Configurable (`ai_configs.daily_user_limit`) | `ai:quota:{userId}:{feature}:{date}` |
| **Upload Guard** | `POST /api/v1/resumes` | 10 uploads / hour | `rl:upload:{userId}` |
| **General API Guard** | All `/api/v1/**` | 120 req / min | `rl:api:{userIdOrIp}` |

Exceeded limits return `429 RATE_LIMIT_EXCEEDED` with `Retry-After` and `X-RateLimit-Remaining` headers.

### 7.2 CORS & Security Headers
- **CORS**: Explicit allowlist via `CORS_ALLOWED_ORIGINS` (e.g., `http://localhost:5173` in dev, exact production domain in prod). Never `*` with `allowCredentials=true`. Allowed methods: `GET, POST, PUT, PATCH, DELETE, OPTIONS`.
- **HTTP Security Headers**: `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, HSTS in production TLS.

---

## 8. Audit Logging (`audit_logs`)

Every critical Admin and security action persists an immutable audit row containing `actor_user_id`, `actor_email`, `action`, `entity_type`, `entity_id`, `before_state` (JSONB), `after_state` (JSONB), `ip_address`, and `created_at`:
- Student activation / deactivation
- Domain, Topic, Subtopic, Prerequisite, and Resource mutations
- Topic weight modifications
- Syllabus version creation & publishing
- AI model/prompt/quota configuration changes
- Security anomalies (e.g., refresh token reuse detection)
