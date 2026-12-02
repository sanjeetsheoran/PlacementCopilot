# PlacementCopilot — Phase 1 Implementation Documentation

> **Phase**: 1 (Project Foundation, Backend, Frontend, Database & Authentication)  
> **Date**: 2026-12-01  
> **Base Blueprint**: Phase 0 Architecture Documents (`docs/architecture/*`, `docs/database/*`, `docs/api/*`)

---

## 1. Implemented Architecture & Package Structure

### Backend (`com.placementcopilot`)
- `common`: `BaseEntity` (UUID PK + `created_at` / `updated_at`), `GlobalExceptionHandler` (`@RestControllerAdvice`), typed `ApiException` hierarchy, `ErrorResponse`, `SecurityUtils`, `TokenHashUtils` (SHA-256 + `SecureRandom`), `RateLimitService` (`InMemoryRateLimitService` with bounded stale-key pruning), `EmailService` (`DevLogEmailService` & `SmtpEmailService`).
- `config`: `AppProperties` (startup validation of >= 32-byte `JWT_SECRET` and rejection of wildcard `*` CORS origins), `SecurityConfig` (stateless JWT, BCrypt strength 12, CORS, JSON 401/403 handlers), `CookieCsrfOriginFilter` (`Origin`/`Referer`/`Sec-Fetch-Site` CSRF defense on cookie-authenticated `/auth/refresh` and `/auth/logout`), `JwtAuthenticationFilter`, `OpenApiConfig`, `AdminBootstrapRunner`.
- `auth`: Entities (`User`, `Role`, `UserRole`, `RefreshToken`, `PasswordResetToken`, `EmailVerificationToken`), Repositories, `JwtService`, `CookieService`, `TokenRevocationService` (`InMemoryTokenRevocationService`), `UserAccountService`, `AuthService`, `AuthController`.
- `user`: `StudentProfile`, `StudentProfileRepository`, `StudentProfileService`, `UserProfileController`.
- `admin`: Minimal `AdminStatusController` (`GET /api/v1/admin/status`, `@PreAuthorize("hasRole('ADMIN')")`) for Phase 1 RBAC boundary verification.
- Planned Module Package Markers (`package-info.java`): `domain`, `roadmap`, `progress`, `productivity`, `ai`, `resume`, `application`, `notification`, `analytics`.

### Frontend (`frontend/src`)
- `app/`: `ThemeProvider` (light/dark/system persisted in `localStorage`), `AppProviders` (`QueryClientProvider` + `AuthProvider`), `router.tsx` (React Router v7).
- `lib/`: `apiClient.ts` (in-memory JWT access token, `credentials: 'include'` HttpOnly refresh cookie, single-flight refresh retry on `401`, structured `ApiClientError`).
- `features/auth/`: `AuthContext`, `authApi`, `authSchemas` (Zod), `RouteGuards` (`ProtectedRoute`, `AdminRoute`, `GuestOnlyRoute`).
- `features/profile/`: `profileApi` & `profileSchema` (Zod).
- `layouts/`: `AuthLayout`, `AppShell` (responsive desktop sidebar + mobile drawer + verification banner + theme toggle + logout).
- `pages/`: `LandingPage`, `RegisterPage`, `LoginPage`, `ForgotPasswordPage`, `ResetPasswordPage`, `VerifyEmailPage`, `WorkspaceHomePage`, `ProfileSettingsPage`, `AdminStatusPage`.

---

## 2. Database Tables & Flyway Migrations Created

Implemented in `backend/src/main/resources/db/migration/V1__init_auth_users_roles_profiles.sql`:
- `users` (UUID PK, unique normalized `email`, `password_hash`, `full_name`, `is_active`, `is_email_verified`, `last_login_at`, timestamps)
- `roles` (seeded with `ROLE_STUDENT` and `ROLE_ADMIN`)
- `user_roles` (FKs to `users` and `roles`, unique `(user_id, role_id)`)
- `refresh_tokens` (SHA-256 `token_hash`, `family_id`, `expires_at`, `revoked_at`, `replaced_by_token_id`, `user_agent`, `ip_address`)
- `password_reset_tokens` (SHA-256 `token_hash`, `expires_at`, `used_at`)
- `email_verification_tokens` (SHA-256 `token_hash`, `expires_at`, `verified_at`)
- `student_profiles` (1:1 with `users`, check constraints on `graduation_year` and `daily_study_minutes_target`)

PostgreSQL extension initialization (`vector`, `pgcrypto`) is configured in `infrastructure/postgres/init.sql`.

---

## 3. Authentication & Security Flow

1. **Registration (`POST /api/v1/auth/register`)**:
   - Enforces password complexity (8+ chars, uppercase, lowercase, digit) and unique normalized email.
   - Hashes password with BCrypt (cost 12), assigns `ROLE_STUDENT` only, creates `student_profiles` row, creates an `EmailVerificationToken`, invokes `EmailService`, issues a 15-minute JWT access token, and sets an `HttpOnly` refresh cookie (`pc_refresh_token`, path `/api/v1/auth`).
2. **Login (`POST /api/v1/auth/login`)**:
   - Verifies BCrypt hash and `isActive` flag, updates `lastLoginAt`, issues JWT + `HttpOnly` refresh cookie.
3. **Refresh Rotation & Reuse Detection (`POST /api/v1/auth/refresh`)**:
   - Reads `pc_refresh_token` cookie, hashes it with SHA-256, verifies expiry and revocation.
   - If a previously rotated (revoked) refresh token is replayed, revokes the entire `family_id` in a committed transaction (`noRollbackFor = UnauthorizedException.class`), clears the cookie, and returns `401 TOKEN_REVOKED`.
4. **Logout (`POST /api/v1/auth/logout`)**:
   - Blacklists the current JWT `jti` until expiry, revokes the refresh token, and clears the cookie.
5. **Password Reset & Email Verification**:
   - Single-use SHA-256-hashed tokens with expiration; password reset revokes all active refresh tokens for the user.
   - `EmailService` uses `DevLogEmailService` (`deliveryMode = DEV_LOG_ONLY`, `deliveredViaExternalProvider = false`) when SMTP is not configured, ensuring the system never falsely claims an external email was sent.

---

## 4. API Endpoints Implemented

| Method | Endpoint | Access | Purpose |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/auth/register` | Public | Student registration + auto `ROLE_STUDENT` + profile creation |
| `POST` | `/api/v1/auth/login` | Public | Email/password login -> JWT + HttpOnly refresh cookie |
| `POST` | `/api/v1/auth/refresh` | Public (Cookie) | Refresh token rotation & reuse detection |
| `POST` | `/api/v1/auth/logout` | Public/Bearer | Token revocation + cookie clearing |
| `POST` | `/api/v1/auth/forgot-password` | Public | Generate password reset token & dispatch via `EmailService` |
| `POST` | `/api/v1/auth/reset-password` | Public | Complete password reset & revoke active refresh tokens |
| `POST` | `/api/v1/auth/change-password` | Authenticated | Change password for current user |
| `POST` | `/api/v1/auth/verify-email` | Public | Verify email token |
| `POST` | `/api/v1/auth/resend-verification` | Authenticated | Regenerate verification token |
| `GET` | `/api/v1/auth/me` | Authenticated | Current user account summary |
| `GET` | `/api/v1/users/me/profile` | Authenticated | Get current user's student profile |
| `PUT` | `/api/v1/users/me/profile` | Authenticated | Update current user's student profile |
| `GET` | `/api/v1/admin/status` | `ROLE_ADMIN` | Minimal Phase 1 RBAC boundary check |

---

## 5. Deviations & Refinements from Phase 0 Blueprint

1. **HttpOnly Cookie Refresh Token Handling**: Updated Phase 0's JSON-body refresh token draft to use `HttpOnly` cookie `pc_refresh_token` per Phase 1 Security Requirement §7 (preventing `localStorage` storage of long-lived tokens).
2. **Additional Phase 1 Tables**: Added `password_reset_tokens` and `email_verification_tokens` to `V1` to support Phase 1's forgot/reset password and email verification flows.
3. **Top-Level `infrastructure/` Directory**: Added `infrastructure/postgres/init.sql` and `infrastructure/nginx/default.conf` per Phase 1 structure.
4. **In-Memory Rate Limiter & JTI Store for Phase 1**: Implemented behind `RateLimitService` and `TokenRevocationService` so Phase 1 runs cleanly without requiring Redis in standalone local runs, while `redis` is wired in `docker-compose.yml` for multi-instance phases.
5. **Email Case-Insensitive Uniqueness**: Enforced via Java lowercasing (`Locale.ROOT`) + standard SQL `UNIQUE (email)` constraint in `V1` rather than a PostgreSQL-only expression index so the exact same Flyway script runs in both PostgreSQL and H2-PostgreSQL tests.

---

## 6. Known Limitations (Phase 1)

- Live Docker Compose container execution and live PostgreSQL 16 verification could not be executed in this workspace session because the Docker Desktop Linux engine daemon is not running and no local PostgreSQL service is installed; automated integration tests verified Flyway `V1` and Hibernate `validate` against H2 in `MODE=PostgreSQL`.
- All Phase 2–10 features (domain selection, syllabus, roadmap, readiness, daily goals, streaks, Gemini AI, resume analysis, RAG, job tracker, admin management) are intentionally not implemented in Phase 1.
