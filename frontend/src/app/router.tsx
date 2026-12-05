import { Navigate, Route, Routes } from 'react-router-dom';
import { AdminRoute, GuestOnlyRoute, ProtectedRoute } from '@/features/auth/RouteGuards';
import { AppShell } from '@/layouts/AppShell';
import { LandingPage } from '@/pages/LandingPage';
import { LoginPage } from '@/pages/LoginPage';
import { RegisterPage } from '@/pages/RegisterPage';
import { ForgotPasswordPage } from '@/pages/ForgotPasswordPage';
import { ResetPasswordPage } from '@/pages/ResetPasswordPage';
import { VerifyEmailPage } from '@/pages/VerifyEmailPage';
import { WorkspaceHomePage } from '@/pages/WorkspaceHomePage';
import { ProfileSettingsPage } from '@/pages/ProfileSettingsPage';
import { AdminStatusPage } from '@/pages/AdminStatusPage';
import { DomainSelectionPage } from '@/pages/DomainSelectionPage';
import { RoadmapsPage } from '@/pages/RoadmapsPage';
import { TopicDetailPage } from '@/pages/TopicDetailPage';
import { CompletedVaultPage } from '@/pages/CompletedVaultPage';
import { ProductivityPage } from '@/pages/ProductivityPage';
import { AiHubPage } from '@/pages/AiHubPage';
import { ResumesPage } from '@/pages/ResumesPage';
import { ApplicationsPage } from '@/pages/ApplicationsPage';
import { NotificationsPage } from '@/pages/NotificationsPage';
import { AdminDomainsPage } from '@/pages/AdminDomainsPage';
import { AdminSyllabusPage } from '@/pages/AdminSyllabusPage';
import { AdminPrerequisitesPage } from '@/pages/AdminPrerequisitesPage';
import { AdminVersionsPage } from '@/pages/AdminVersionsPage';
import { AdminKnowledgePage } from '@/pages/AdminKnowledgePage';
import { AdminAuditLogsPage } from '@/pages/AdminAuditLogsPage';
import { AdminStudentsPage } from '@/pages/AdminStudentsPage';
import { AdminAiConfigsPage } from '@/pages/AdminAiConfigsPage';

export function AppRoutes() {
  return (
    <Routes>
      <Route path="/" element={<LandingPage />} />
      <Route path="/verify-email" element={<VerifyEmailPage />} />

      <Route element={<GuestOnlyRoute />}>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/reset-password" element={<ResetPasswordPage />} />
      </Route>

      <Route element={<ProtectedRoute />}>
        <Route path="/app" element={<AppShell />}>
          <Route index element={<WorkspaceHomePage />} />
          <Route path="domains" element={<DomainSelectionPage />} />
          <Route path="roadmap" element={<RoadmapsPage />} />
          <Route path="roadmap/tracks/:domainId" element={<RoadmapsPage />} />
          <Route path="roadmap/topics/:topicId" element={<TopicDetailPage />} />
          <Route path="vault" element={<CompletedVaultPage />} />
          <Route path="productivity" element={<ProductivityPage />} />
          <Route path="ai" element={<AiHubPage />} />
          <Route path="resumes" element={<ResumesPage />} />
          <Route path="resume" element={<Navigate to="/app/resumes" replace />} />
          <Route path="applications" element={<ApplicationsPage />} />
          <Route path="notifications" element={<NotificationsPage />} />
          <Route path="profile" element={<ProfileSettingsPage />} />
        </Route>
      </Route>

      <Route element={<AdminRoute />}>
        <Route path="/admin" element={<AppShell />}>
          <Route index element={<AdminStatusPage />} />
          <Route path="students" element={<AdminStudentsPage />} />
          <Route path="domains" element={<AdminDomainsPage />} />
          <Route path="syllabus" element={<AdminSyllabusPage />} />
          <Route path="prerequisites" element={<AdminPrerequisitesPage />} />
          <Route path="versions" element={<AdminVersionsPage />} />
          <Route path="knowledge" element={<AdminKnowledgePage />} />
          <Route path="ai-configs" element={<AdminAiConfigsPage />} />
          <Route path="audit-logs" element={<AdminAuditLogsPage />} />
        </Route>
      </Route>

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
