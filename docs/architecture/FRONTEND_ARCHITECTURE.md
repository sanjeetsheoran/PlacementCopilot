# PlacementCopilot — Frontend Architecture

> **Stack**: React 19 + TypeScript + Vite + Tailwind CSS + shadcn/ui + React Router v7 + TanStack Query v5 + React Hook Form + Zod  
> **UI Principle**: Clean, restrained, high-density SaaS workspace with light & dark themes, real backend-driven states, and zero business logic inside React components.

---

## 1. Architectural Principles

1. **Zero Business Logic in Components**: Readiness formulas, prerequisite eligibility, streak rules, and AI prompt/schema logic live exclusively on the Spring Boot backend. Frontend components receive typed DTOs and handle presentation, form validation (Zod), and optimistic/invalidated UI state via TanStack Query.
2. **Zero Secrets in Frontend**: Only `VITE_API_BASE_URL` (public API base path) is exposed to Vite. No Gemini API keys or internal credentials ever enter frontend code.
3. **Feature-Based Folder Structure**:
   ```text
   frontend/src/
   ├── app/
   │   ├── App.tsx
   │   ├── router.tsx                 # Route definitions & lazy-loaded route boundaries
   │   ├── providers.tsx              # QueryClientProvider, AuthProvider, ThemeProvider, Toaster
   │   └── queryClient.ts             # Shared TanStack Query defaults & error handling
   ├── components/
   │   ├── ui/                        # shadcn/ui primitives (Button, Card, Dialog, Sheet, Table, Tabs, Badge, etc.)
   │   └── shared/                    # PageHeader, EmptyState, ErrorState, LoadingSkeleton, ReadinessRing, ConfirmDialog
   ├── layouts/
   │   ├── PublicLayout.tsx           # Auth pages (Login / Register)
   │   ├── StudentShell.tsx           # Collapsible Sidebar + Topbar (Theme toggle, Notification bell, Profile menu)
   │   └── AdminShell.tsx             # Dedicated Admin Sidebar + Topbar
   ├── features/
   │   ├── auth/                      # LoginForm, RegisterForm, AuthContext, ProtectedRoute, RoleGuard
   │   ├── onboarding/                # Multi-domain selection & profile setup wizard
   │   ├── dashboard/                 # Readiness overview, today's 3 goals, streak summary, next recommended topics
   │   ├── roadmap/                   # Track selector, Study Queue, Topic/Subtopic Drawer, Completed Vault
   │   ├── productivity/              # Daily goals manager, Pomodoro/Study timer, Streak heatmap, Weekly charts
   │   ├── ai/                        # Study Assistant chat, Mock Interview runner, Question Generator, AI Mentor
   │   ├── resume/                    # Resume upload/list, ATS Analyzer, Resume-JD Matcher
   │   ├── applications/              # Kanban board (Wishlist -> Offer + Rejected) & timeline drawer
   │   ├── notifications/             # Notification center & preference toggles
   │   ├── profile/                   # Student profile & security settings
   │   └── admin/                     # Students, Domains, Topics/Subtopics, DAG Prereqs, Versions, AI Config, Audit Logs
   ├── lib/
   │   ├── apiClient.ts               # Fetch/Axios wrapper with JWT injection & single-flight refresh retry
   │   ├── queryKeys.ts               # Centralized TanStack Query key factory
   │   └── utils.ts                   # cn(), date formatting, safe URL helper
   └── types/                         # TypeScript interfaces mirroring backend DTOs
   ```

---

## 2. Page Structure & Routing Architecture

### 2.1 Public & Onboarding Routes
| Route | Page | Access | Purpose |
| :--- | :--- | :--- | :--- |
| `/login` | `LoginPage` | Public (redirects if logged in) | Student & Admin login via React Hook Form + Zod. |
| `/register` | `RegisterPage` | Public | Student registration; auto-enrolls Common Foundation. |
| `/onboarding` | `OnboardingPage` | `ROLE_STUDENT` | Multi-domain selection (`Common Foundation` locked-on), target role, daily study target. |

### 2.2 Student Application Routes (`/app/*`, wrapped in `StudentShell`)
| Route | Page | Core Capabilities |
| :--- | :--- | :--- |
| `/app/dashboard` | `DashboardPage` | Overall & per-track readiness cards (with progress-only disclaimer), today's 3 core goals + custom goals, current streak, weekly study minutes chart, next recommended topics, application funnel snapshot. |
| `/app/roadmap` | `RoadmapPage` | Track switcher tabs (`Common Foundation` + enrolled tracks), **Study Queue** (Unlocked/In-Progress/Locked topics with blocking prereq badges), **2-level Topic -> Subtopic checklist**, resource links, and **Completed Vault** tab with revision notes. |
| `/app/productivity` | `ProductivityPage` | Daily Goals workspace (3 core slots + custom goals), live Study Timer / manual session logger, 90-day streak activity heatmap, weekly progress breakdown. |
| `/app/ai` | `AiHubPage` | Tabbed/routed AI workspace: **Study Assistant**, **Mock Interview**, **Practice Questions**, **Personalized Mentor**, and **Evaluation History**. |
| `/app/resumes` | `ResumesPage` | PDF/DOCX upload, primary resume selector, **ATS Resume Analyzer**, and **Resume vs JD Matcher** with missing-skill topic links. |
| `/app/applications` | `ApplicationsPage` | Interactive **Kanban Board** (`Wishlist`, `Applied`, `Online Assessment`, `Interview`, `Offer`) + dedicated `Rejected` tab/lane, drag/dropdown stage transition, detail drawer with immutable `application_events` timeline. |
| `/app/notifications` | `NotificationsPage` | Notification feed, mark-all-read, and preference toggles. |
| `/app/profile` | `ProfilePage` | Profile details, domain enrollment management, notification preferences, change password. |

### 2.3 Admin Routes (`/admin/*`, wrapped in `AdminShell`, guarded by `ROLE_ADMIN`)
| Route | Page | Core Capabilities |
| :--- | :--- | :--- |
| `/admin/overview` | `AdminDashboardPage` | Platform KPIs (active students, domain distribution, avg readiness, AI token usage & latency, application funnel). |
| `/admin/students` | `AdminStudentsPage` | Searchable student table, readiness summary, activate/deactivate toggle with reason modal. |
| `/admin/syllabus` | `AdminSyllabusPage` | Domain CRUD, Canonical Topic & Weight CRUD, `domain_topics` mapping, Subtopic CRUD (strict 2 levels), Prerequisite DAG editor (visual dependency list + server cycle validation), Resource manager, Syllabus Version Draft/Publish workflow. |
| `/admin/ai-config` | `AdminAiConfigPage` | Configure Gemini model, temperature, max tokens, daily user quota, and prompt overrides per AI feature. |
| `/admin/audit-logs` | `AdminAuditLogsPage` | Filterable audit log table with before/after JSON diff viewer. |

---

## 3. Component Hierarchy & Design System

```text
App
└── Providers (ThemeProvider -> QueryClientProvider -> AuthProvider)
    └── AppRouter
        ├── ProtectedRoute (Authenticated?)
        │   └── RoleGuard (ROLE_STUDENT | ROLE_ADMIN)
        │       └── StudentShell / AdminShell
        │           ├── SidebarNav (collapsible desktop + mobile Sheet)
        │           ├── TopHeader (Breadcrumb, Quick Study Timer, ThemeToggle, NotificationPopover, UserMenu)
        │           └── <Outlet /> -> Feature Page
        │               ├── PageHeader
        │               ├── AsyncBoundary (LoadingSkeleton | ErrorState with Retry | EmptyState)
        │               └── Feature Widgets (Cards, Charts, Forms, Drawers)
```

### 3.1 UI/UX Standards
- **Theme System**: CSS custom properties (`--background`, `--foreground`, `--card`, `--primary`, `--muted`, `--border`, `--destructive`) toggled via `.dark` class on `<html>`, persisted in `localStorage`, defaulting to system preference (`light` / `dark` / `system`).
- **Typography & Spacing**: Clean sans-serif (`Inter` / system UI) + monospace (`JetBrains Mono`) for code/scores, 4px/8px spacing grid, subtle 1px borders (`border-border`), restrained `150ms–200ms` transitions, zero heavy glassmorphism or neon gradients.
- **Data Visualizations**: Real data-only charts (using lightweight Recharts or clean SVG components built with shadcn/ui styling) with explicit empty states when a student has 0 logged sessions.
- **Accessibility**: Keyboard-navigable Radix primitives (via `shadcn/ui`), visible focus rings, ARIA labels on icon buttons, semantic status badges (never color-only).

---

## 4. State Management & API Integration Strategy

| State Category | Tool / Mechanism | Strategy |
| :--- | :--- | :--- |
| **Server State** | TanStack Query v5 | All API reads/writes use centralized `queryKeys`. Mutations invalidate affected keys (e.g., toggling a subtopic invalidates `readiness`, `roadmap.trackQueue`, `roadmap.vault`, and `analytics.overview`). |
| **Auth Session** | React Context + Memory + Http/Storage strategy | Access token kept in memory (React ref/state) to minimize XSS exposure; refresh token handled via `/auth/refresh` (with single-flight Promise lock so concurrent `401` responses trigger only **one** refresh call and replay queued requests). |
| **Form State** | React Hook Form + Zod | Every form (login, register, profile, goal creation, application modal, admin syllabus editors) shares strict Zod schemas matching backend Bean Validation constraints. |
| **UI Ephemeral State** | Local `useState` / URL `useSearchParams` | Filters, active tabs, selected drawers, and Kanban search live in URL query params or local component state. |

---

## 5. Responsive Design Strategy
- **Mobile (`< 768px`)**: Sidebar collapses into slide-over `Sheet`; Kanban board switches to stage-tabbed list view or horizontally scrollable snap columns; tables convert to compact cards or horizontal-scroll containers.
- **Tablet (`768px – 1024px`)**: Icon-rail collapsible sidebar; 2-column dashboard grid.
- **Desktop (`>= 1024px`)**: Full sidebar + contextual detail drawers (e.g., clicking a Topic opens its Subtopics & Resources in a side sheet without losing scroll position in the Study Queue).
