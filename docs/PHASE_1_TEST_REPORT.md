# PlacementCopilot — Phase 1 Final Verification & Test Report

> **Date**: 2026-12-01  
> **Java Version**: `21.0.10` (`<release>21</release>`)  
> **Node / npm**: `v24.19.0` / `11.17.0`  
> **Docker CLI / Compose**: `29.7.2` / `v5.4.0` (Daemon unavailable in this environment)

---

## 1. Executed Automated Tests Summary

| Suite / Check | Command Executed | Scope & Environment | Result |
| :--- | :--- | :--- | :--- |
| **Backend Unit, Integration & JAR Build** | `$env:JAVA_HOME="C:\Program Files\Java\jdk-21.0.10"; .\mvnw.cmd package` | JUnit 5 + Mockito + Spring Boot 3.5.16 + MockMvc + Flyway `V1` + Hibernate `validate` on H2 `MODE=PostgreSQL` (`test` profile) + JAR packaging | **PASSED** (`10/10` tests passed, `0` failures, `0` errors, `0` skipped) |
| **Frontend TypeScript Check** | `npm run typecheck` (`tsc --noEmit`) | Strict TypeScript compilation across `frontend/src` | **PASSED** (`0` errors) |
| **Frontend Component & Flow Tests** | `npm test` (`vitest run`) | Vitest + React Testing Library + jsdom (fetch mocked at network boundary for auth/routing tests) | **PASSED** (`5/5` tests passed) |
| **Frontend Production Build** | `npm run build` (`tsc -b && vite build`) | Production bundle compilation | **PASSED** (`dist/` built in 11.76s) |
| **Docker Compose Static Validation** | `docker compose config -q` | YAML & service definition schema check | **PASSED** (`exit code 0`) |

---

## 2. Real PostgreSQL Verification Results

- **Status**: **NOT VERIFIED**
- **Reason**: Docker Desktop Linux engine (`//./pipe/dockerDesktopLinuxEngine`) is not running (`docker info` fails to connect to daemon) and no local PostgreSQL server is installed (`Get-Service *postgres*` / `psql` unavailable).
- **What Was Verified Instead (Clearly Distinguished)**:
  - `V1__init_auth_users_roles_profiles.sql` was verified via Flyway + Hibernate `ddl-auto: validate` against H2 `2.3` in `MODE=PostgreSQL` (`10/10` backend tests passing), confirming table DDL, foreign keys, unique constraints, check constraints, seeded `roles`, and UUID persistence.
  - `infrastructure/postgres/init.sql` (`CREATE EXTENSION IF NOT EXISTS vector;`, `pgcrypto`) and `docker-compose.yml` (`pgvector/pgvector:pg16` with `pg_isready` health check) are statically validated, **not runtime-verified against live PostgreSQL 16**.

---

## 3. Security Verification & Gap Closure Audit

| Security Area | Findings & Verification Evidence |
| :--- | :--- |
| **Refresh-Token Cookie Flags** | `CookieService` sets `httpOnly(true)`, `path("/api/v1/auth")`, `sameSite` (`Lax` default), and `secure` (`false` in dev HTTP, `true` default in `application-prod.yml`). Refresh tokens are never returned in JSON or stored in `localStorage`. |
| **CORS & Credentials** | `SecurityConfig` configures `allowCredentials(true)` with explicit `app.cors.allowed-origins`. **Gap Closed**: Added startup validation in `AppProperties.validate()` rejecting wildcard `*` origins when credentials are enabled. |
| **CSRF Protection for Cookie Endpoints** | **Gap Identified & Closed**: While Bearer-authenticated endpoints are immune to CSRF, `/api/v1/auth/refresh` and `/api/v1/auth/logout` consume the `HttpOnly` refresh cookie. Added `CookieCsrfOriginFilter` rejecting `Sec-Fetch-Site: cross-site`, `Origin: null`, and untrusted `Origin`/`Referer` headers with `403 CSRF_ORIGIN_REJECTED` (verified alongside CORS in `AuthAndProfileIntegrationTest`). |
| **JWT Expiration & Signature** | `JwtService` signs HS256 using >= 32-byte `JWT_SECRET` (validated at startup), enforces `iss = placementcopilot-api`, and rejects tampered or expired JWTs (`JwtServiceUnitTest`, `SecurityComponentsUnitTest`). `JwtAuthenticationFilter` also verifies `user.isActive()` and `TokenRevocationService.isRevoked(jti)`. |
| **Refresh Rotation & Reuse Detection** | Every `/auth/refresh` rotates the opaque 256-bit token in `refresh_tokens` (stored as SHA-256 hash) within the same `family_id`. Replaying a revoked token triggers `revokeFamily(...)` under `@Transactional(noRollbackFor = UnauthorizedException.class)` and returns `401 TOKEN_REVOKED` (verified in `AuthAndProfileIntegrationTest`). |
| **Password Reset Single-Use & Expiry** | `PasswordResetToken` stores SHA-256 hash with 30-minute expiry (`app.tokens.password-reset-expiry-minutes`). Completing reset marks `used_at`, updates BCrypt (cost 12) hash, revokes all active refresh tokens, and rejects replay with `400 RESET_TOKEN_USED`. **Gap Closed**: Added IP rate limiting on `/auth/reset-password` and `/auth/verify-email` in `AuthController`. |
| **RBAC & User Data Isolation** | `/api/v1/admin/**` requires `ROLE_ADMIN` (`SecurityConfig` + `@PreAuthorize("hasRole('ADMIN')")`); students receive `403 FORBIDDEN`. Student profile & account endpoints derive `userId` strictly from `SecurityUtils.getCurrentUserId()` (never client-supplied IDs). |
| **Sensitive Data in Logs** | `AuthService` logs only `userId` and `familyId` (never passwords, JWTs, or raw reset/refresh tokens). `DevLogEmailService` suppresses `devPreviewUrl` and token links outside `dev`/`test` profiles (verified in `SecurityComponentsUnitTest`). |

---

## 4. In-Memory Service Limitations & Redis Migration Plan

Both `InMemoryRateLimitService` and `InMemoryTokenRevocationService` are intentionally scoped to single-instance Phase 1 execution:

1. **Current Limitations & Multi-Instance Risks**:
   - **No Cross-Replica State**: If two or more backend instances run behind a load balancer, a user's rate-limit counter is split across replicas (allowing `N * limit` requests) and an access token revoked via `/logout` on Instance A remains accepted on Instance B until its 15-minute `exp` expires.
   - **Process Restart Loss**: In-memory maps are cleared on JVM restart (logged-out access tokens within their remaining `<15m` window would not stay blacklisted across restarts, and rate-limit windows reset).
   - **Memory Bounds**: `InMemoryRateLimitService` now prunes stale keys above 1,024 entries (`PRUNE_THRESHOLD`), and `InMemoryTokenRevocationService` prunes expired JTIs on `revoke()`.
2. **Abstraction Readiness**:
   - **Gap Closed**: `TokenRevocationService` was extracted into a clean Java interface (`revoke(String jti, Instant expiresAt)`, `isRevoked(String jti)`), matching `RateLimitService` (`checkAndConsume(String key, int maxRequests, long windowSeconds)`).
   - Neither `AuthService`, `AuthController`, nor `JwtAuthenticationFilter` depends on the in-memory implementations—only on the interfaces.
3. **Redis Migration Requirements (Future Phase)**:
   - Add `spring-boot-starter-data-redis` + `StringRedisTemplate`.
   - Implement `RedisTokenRevocationService` using `SETEX jwt:blacklist:{jti} <ttlSeconds> "1"` and `HAS_KEY`.
   - Implement `RedisRateLimitService` using atomic Lua sliding-window / sorted-set (`ZREMRANGEBYSCORE` + `ZCARD` + `ZADD` + `EXPIRE`).
   - Activate via `@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")` with zero business-logic changes in `AuthService` or controllers.

---

## 5. Docker Verification Results

- **Status**: **NOT VERIFIED** (Runtime) / **PASSED** (Static Config)
- **Static Check**: `docker compose config -q` exited `0` confirming valid Compose YAML for `postgres` (`pgvector/pgvector:pg16`), `redis` (`redis:7-alpine`), `backend` (Java 21 Dockerfile), and `frontend` (Node 22 + Nginx 1.27 Dockerfile).
- **Runtime Verification**: **NOT VERIFIED** — Docker Desktop daemon (`//./pipe/dockerDesktopLinuxEngine`) is unavailable in this environment, so containers were not started and live `backend -> postgres` and `frontend -> backend` container networking could not be executed.

---

## 6. Remaining Limitations

1. Live PostgreSQL 16 + `pgvector` container execution and live Flyway verification on PostgreSQL 16 remain **NOT VERIFIED** until Docker Desktop or PostgreSQL 16 is started.
2. Live Docker Compose multi-container startup and live browser E2E against running containers remain **NOT VERIFIED** in this environment.
3. Rate limiting and JWT JTI blacklisting remain single-node in-memory implementations until Redis integration in later phases.

---

## 7. Exact Windows PowerShell Commands

```powershell
# 1. Start Docker Desktop first, then validate and launch all services
Copy-Item .env.example .env
docker compose config -q
docker compose up --build

# 2. Check running container health (in a separate PowerShell window)
docker compose ps

# 3. Run backend tests and package executable JAR (Java 21 + Maven Wrapper)
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
cd backend
.\mvnw.cmd package

# 4. Run frontend typecheck, tests, and production build
cd ..\frontend
npm run typecheck
npm test
npm run build
```
