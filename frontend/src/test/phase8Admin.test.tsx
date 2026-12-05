import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AppProviders } from '@/app/providers';
import { AppRoutes } from '@/app/router';
import { setAccessToken } from '@/lib/apiClient';

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'content-type': 'application/json' },
  });
}

function renderWithRouter(initialEntries: string[]) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AppProviders>
        <AppRoutes />
      </AppProviders>
    </MemoryRouter>
  );
}

const adminSession = {
  accessToken: 'admin-jwt-p8',
  tokenType: 'Bearer',
  expiresInSeconds: 900,
  user: {
    id: 'a-p8-1',
    fullName: 'Platform Admin',
    email: 'admin@placementcopilot.local',
    emailVerified: true,
    active: true,
    roles: ['ROLE_ADMIN'],
  },
};

describe('PlacementCopilot Phase 8 Admin Console Flows', () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    setAccessToken(null);
    window.localStorage.clear();
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    vi.restoreAllMocks();
  });

  it('renders platform analytics on /admin overview page', async () => {
    globalThis.fetch = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) return jsonResponse(adminSession);
      if (url.endsWith('/admin/status')) {
        return jsonResponse({
          status: 'AUTHORIZED',
          adminUserId: 'a-p8-1',
          timestamp: '2026-12-02T11:00:00Z',
        });
      }
      if (url.endsWith('/admin/analytics/platform')) {
        return jsonResponse({
          totalStudents: 42,
          activeStudents: 40,
          verifiedStudents: 38,
          studentsWithActiveStreak: 19,
          totalDomains: 8,
          totalTopics: 36,
          totalSubtopics: 144,
          publishedSyllabusVersions: 1,
          totalResumes: 27,
          averageAtsScore: 78.4,
          totalApplications: 64,
          applicationFunnel: {
            WISHLIST: 12,
            APPLIED: 24,
            ONLINE_ASSESSMENT: 10,
            INTERVIEW: 11,
            OFFER: 4,
            REJECTED: 3,
          },
          totalAiRequests: 310,
          failedOrLimitedAiRequests: 6,
          aiErrorRatePercent: 1.94,
          totalAiTokens: 128400,
          domainEnrollments: [
            { domainId: 'd-1', domainName: 'Common Foundation', mandatory: true, enrolledCount: 42 },
          ],
          aiFeatureUsage: [
            { featureKey: 'STUDY_ASSISTANT', totalCalls: 180, successCalls: 177, errorOrLimitedCalls: 3, totalTokens: 74000 },
          ],
        });
      }
      return jsonResponse({ error: 'NOT_FOUND' }, 404);
    });

    renderWithRouter(['/admin']);

    expect(await screen.findByText('AUTHORIZED')).toBeInTheDocument();
    expect(await screen.findByText('42')).toBeInTheDocument();
    expect(screen.getByText('36 topics')).toBeInTheDocument();
    expect(screen.getByText('64 apps')).toBeInTheDocument();
    expect(screen.getByText('STUDY_ASSISTANT')).toBeInTheDocument();
  });

  it('lists, inspects, and toggles student status with audit reason on /admin/students', async () => {
    const user = userEvent.setup();
    let activeFlag = true;

    const studentRow = () => ({
      userId: 'stu-1',
      fullName: 'Vikram Patel',
      email: 'vikram@example.com',
      active: activeFlag,
      emailVerified: true,
      lastLoginAt: null,
      createdAt: '2026-12-01T10:00:00Z',
      collegeName: 'NIT Trichy',
      targetRole: 'SDE-1',
      experienceLevel: 'STUDENT',
      overallReadinessPercent: 54.0,
      currentStreak: 4,
      longestStreak: 9,
      enrolledDomainsCount: 2,
      applicationsCount: 3,
    });

    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const method = init?.method ?? 'GET';
      if (url.endsWith('/auth/refresh')) return jsonResponse(adminSession);
      if (url.includes('/admin/students?')) {
        return jsonResponse({
          content: [studentRow()],
          page: 0,
          size: 15,
          totalElements: 1,
          totalPages: 1,
          last: true,
        });
      }
      if (url.endsWith('/admin/students/stu-1') && method === 'GET') {
        return jsonResponse({
          ...studentRow(),
          degree: 'B.Tech',
          graduationYear: 2027,
          dailyStudyMinutesTarget: 120,
          timezone: 'Asia/Kolkata',
          tracks: [
            {
              domainId: 'd-1',
              domainName: 'Common Foundation',
              domainSlug: 'common-foundation',
              mandatory: true,
              priorityWeight: 10,
              readinessPercent: 54.0,
              completedWeight: 27,
              totalWeight: 50,
              completedTopics: 3,
              totalTopics: 5,
            },
          ],
          weeklyStudyMinutes: 180,
          totalResumes: 1,
          applicationFunnel: { WISHLIST: 1, APPLIED: 2 },
        });
      }
      if (url.endsWith('/admin/students/stu-1/status') && method === 'PATCH') {
        const body = JSON.parse(String(init?.body));
        activeFlag = body.active;
        return jsonResponse(studentRow());
      }
      return jsonResponse({ error: 'NOT_FOUND' }, 404);
    });
    globalThis.fetch = fetchMock;

    renderWithRouter(['/admin/students']);

    expect(await screen.findByText('Vikram Patel')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Inspect/i }));
    expect(await screen.findByText('Student Summary')).toBeInTheDocument();
    expect(await screen.findByText('180 min')).toBeInTheDocument();
    await user.click(screen.getAllByRole('button').find((b) => b.closest('[aria-label="Student Progress Detail"]'))!);

    await user.click(screen.getByRole('button', { name: /^Deactivate$/i }));
    await user.click(screen.getByRole('button', { name: /Confirm Deactivation/i }));

    await waitFor(() => {
      const call = fetchMock.mock.calls.find(
        ([u, i]) => String(u).endsWith('/admin/students/stu-1/status') && i?.method === 'PATCH'
      );
      expect(call).toBeTruthy();
      expect(activeFlag).toBe(false);
    });
  });

  it('updates AI configs and renders before/after JSON diff in Audit Logs', async () => {
    const user = userEvent.setup();
    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const method = init?.method ?? 'GET';
      if (url.endsWith('/auth/refresh')) return jsonResponse(adminSession);
      if (url.endsWith('/admin/ai-configs') && method === 'GET') {
        return jsonResponse([
          {
            id: 'cfg-1',
            featureKey: 'STUDY_ASSISTANT',
            modelName: 'gemini-2.5-flash',
            fallbackModelName: 'gemini-2.0-flash',
            temperature: 0.3,
            maxOutputTokens: 2048,
            dailyUserLimit: 50,
            systemPromptOverride: null,
            enabled: true,
            updatedBy: null,
            updatedAt: '2026-12-02T10:00:00Z',
          },
        ]);
      }
      if (url.endsWith('/admin/ai-configs/STUDY_ASSISTANT') && method === 'PUT') {
        const body = JSON.parse(String(init?.body));
        return jsonResponse({
          id: 'cfg-1',
          featureKey: 'STUDY_ASSISTANT',
          ...body,
          updatedBy: 'a-p8-1',
          updatedAt: '2026-12-02T11:30:00Z',
        });
      }
      if (url.includes('/admin/audit-logs?')) {
        return jsonResponse({
          content: [
            {
              id: 'aud-1',
              actorUserId: 'a-p8-1',
              actorEmail: 'admin@placementcopilot.local',
              action: 'UPDATE_AI_CONFIG',
              entityType: 'AI_CONFIG',
              entityId: 'cfg-1',
              beforeState: JSON.stringify({ dailyUserLimit: 50 }),
              afterState: JSON.stringify({ dailyUserLimit: 90 }),
              ipAddress: '127.0.0.1',
              createdAt: '2026-12-02T11:30:00Z',
            },
          ],
          page: 0,
          size: 15,
          totalElements: 1,
          totalPages: 1,
          last: true,
        });
      }
      return jsonResponse({ error: 'NOT_FOUND' }, 404);
    });
    globalThis.fetch = fetchMock;

    renderWithRouter(['/admin/ai-configs']);
    expect(await screen.findByText('AI Configuration Manager')).toBeInTheDocument();

    const quotaInput = screen.getByLabelText('Daily User Quota');
    await user.clear(quotaInput);
    await user.type(quotaInput, '90');
    await user.click(screen.getByRole('button', { name: /Save STUDY_ASSISTANT/i }));

    expect(await screen.findByText(/Updated AI config for STUDY_ASSISTANT/i)).toBeInTheDocument();

    await user.click(screen.getByRole('link', { name: /Audit Logs/i }));
    expect(await screen.findByText('UPDATE_AI_CONFIG')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Before \/ After JSON/i }));
    expect(await screen.findByText('Before State')).toBeInTheDocument();
    expect(screen.getByText('After State')).toBeInTheDocument();
  });

  it('displays PREREQUISITE_CYCLE alert when admin creates a cyclic edge', async () => {
    const user = userEvent.setup();
    globalThis.fetch = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const method = init?.method ?? 'GET';
      if (url.endsWith('/auth/refresh')) return jsonResponse(adminSession);
      if (url.endsWith('/admin/topics')) {
        return jsonResponse([
          {
            id: 'top-a',
            slug: 'oop',
            title: 'OOP Foundations',
            description: null,
            weight: 10,
            estimatedHours: 6,
            difficulty: 'BEGINNER',
            active: true,
            subtopics: [],
            prerequisiteTopicIds: [],
            domainMappings: [],
          },
          {
            id: 'top-b',
            slug: 'dsa',
            title: 'DSA Basics',
            description: null,
            weight: 12,
            estimatedHours: 8,
            difficulty: 'INTERMEDIATE',
            active: true,
            subtopics: [],
            prerequisiteTopicIds: [],
            domainMappings: [],
          },
        ]);
      }
      if (url.endsWith('/admin/prerequisites') && method === 'GET') {
        return jsonResponse([]);
      }
      if (url.endsWith('/admin/prerequisites') && method === 'POST') {
        return jsonResponse(
          { error: 'PREREQUISITE_CYCLE', message: 'Adding this edge creates a circular dependency' },
          400
        );
      }
      return jsonResponse({ error: 'NOT_FOUND' }, 404);
    });

    renderWithRouter(['/admin/prerequisites']);
    expect(await screen.findByText('Prerequisite DAG Manager')).toBeInTheDocument();
    await screen.findAllByRole('option', { name: /OOP Foundations/i });

    const selects = screen.getAllByRole('combobox');
    await user.selectOptions(selects[0], 'top-a');
    await user.selectOptions(selects[1], 'top-b');
    await user.click(screen.getByRole('button', { name: /Add Dependency/i }));

    expect(await screen.findByText(/PREREQUISITE_CYCLE/i)).toBeInTheDocument();
  });
});
