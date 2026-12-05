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

const studentSession = {
  accessToken: 'test-token-p7',
  tokenType: 'Bearer',
  expiresInSeconds: 900,
  user: {
    id: 'u-p7-1',
    fullName: 'Riya Sharma',
    email: 'riya@example.com',
    emailVerified: true,
    active: true,
    roles: ['STUDENT'],
  },
};

describe('PlacementCopilot Phase 7 Frontend Flows (Applications, Notifications & Analytics)', () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    setAccessToken(null);
    window.localStorage.clear();
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    vi.restoreAllMocks();
  });

  it('renders live DB analytics overview, funnel & 30-day trend on WorkspaceHomePage', async () => {
    globalThis.fetch = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) return jsonResponse(studentSession);
      if (url.endsWith('/users/me/profile')) {
        return jsonResponse({
          userId: 'u-p7-1',
          fullName: 'Riya Sharma',
          email: 'riya@example.com',
          emailVerified: true,
          roles: ['STUDENT'],
          collegeName: 'IIT Delhi',
          degree: 'B.Tech CSE',
          graduationYear: 2027,
          targetRole: 'Backend Engineer',
          experienceLevel: 'STUDENT',
          dailyStudyMinutesTarget: 150,
          timezone: 'Asia/Kolkata',
        });
      }
      if (url.endsWith('/notifications/unread-count')) {
        return jsonResponse({ unreadCount: 2 });
      }
      if (url.endsWith('/analytics/student/overview')) {
        return jsonResponse({
          readiness: {
            overallReadinessPercent: 68.5,
            totalUniqueWeight: 80,
            completedUniqueWeight: 54.8,
            uniqueTopicsCount: 10,
            completedUniqueTopicsCount: 6,
            disclaimer: 'Canonical curriculum weighted readiness',
            tracks: [
              {
                domainId: 'dom-1',
                domainName: 'Java Backend',
                domainSlug: 'java-backend',
                mandatory: false,
                priorityWeight: 10,
                readinessPercent: 68.5,
                completedWeight: 54.8,
                totalWeight: 80,
                completedTopics: 6,
                totalTopics: 10,
              },
            ],
          },
          currentStreak: 5,
          longestStreak: 12,
          studiedToday: true,
          todayMinutes: 90,
          todayCoreGoalsCompleted: 2,
          todayCoreGoalsTotal: 3,
          weeklyStudyMinutes: 420,
          weeklyDailyAverageMinutes: 60,
          weeklyActiveDays: 5,
          totalResumes: 1,
          latestAtsScore: 84,
          latestMatchPercentage: 79,
          totalAiEvaluations: 4,
          averageEvaluationScore: 81.5,
          unreadNotifications: 2,
          applicationFunnel: {
            WISHLIST: 1,
            APPLIED: 3,
            ONLINE_ASSESSMENT: 1,
            INTERVIEW: 2,
            OFFER: 1,
            REJECTED: 0,
          },
          totalApplications: 8,
          nextRecommendedTopics: [
            {
              topicId: 'top-1',
              slug: 'spring-security-jwt',
              title: 'Spring Security JWT',
              weight: 9,
              estimatedHours: 6,
              difficulty: 'INTERMEDIATE',
              progressStatus: 'NOT_STARTED',
              currentFocus: true,
              completedSubtopics: 0,
              totalSubtopics: 4,
              primaryDomainId: 'dom-1',
              primaryDomainName: 'Java Backend',
              sharedDomainNames: [],
            },
          ],
        });
      }
      if (url.includes('/analytics/student/trend')) {
        return jsonResponse({
          startDate: '2026-11-03',
          endDate: '2026-12-02',
          timezone: 'Asia/Kolkata',
          days: 30,
          points: [
            { date: '2026-12-01', studyMinutes: 60, goalsCompleted: 2, applicationsCreated: 1 },
            { date: '2026-12-02', studyMinutes: 90, goalsCompleted: 2, applicationsCreated: 2 },
          ],
        });
      }
      return jsonResponse({ error: 'NOT_FOUND' }, 404);
    });

    renderWithRouter(['/app']);

    expect(await screen.findByText('68.5%')).toBeInTheDocument();
    expect(screen.getByText('420 min')).toBeInTheDocument();
    expect(screen.getByText('8 apps')).toBeInTheDocument();
    expect(screen.getByText('Spring Security JWT')).toBeInTheDocument();
    expect(screen.getByLabelText('30-day study minutes trend chart')).toBeInTheDocument();
    expect(screen.getByLabelText('2 unread notifications')).toHaveTextContent('2');
  });

  it('moves application stage on Kanban board and views immutable timeline drawer', async () => {
    const user = userEvent.setup();
    let currentStage = 'WISHLIST';

    const makeApp = () => ({
      id: 'app-1',
      companyName: 'Atlassian',
      roleTitle: 'Backend Intern',
      stage: currentStage,
      domainId: null,
      domainName: 'Java Backend',
      resumeId: null,
      resumeFilename: 'riya_cv.pdf',
      jobUrl: null,
      location: 'Bengaluru',
      ctcOrStipend: '80k/month',
      appliedDate: '2026-12-01',
      nextActionDate: '2026-12-10',
      notes: 'Prepared DSA rounds',
      displayOrder: 0,
      createdAt: '2026-12-01T10:00:00Z',
      updatedAt: '2026-12-02T10:00:00Z',
    });

    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const method = init?.method ?? 'GET';

      if (url.endsWith('/auth/refresh')) return jsonResponse(studentSession);
      if (url.endsWith('/notifications/unread-count')) return jsonResponse({ unreadCount: 0 });
      if (url.endsWith('/domains/me')) return jsonResponse([]);
      if (url.endsWith('/resumes')) return jsonResponse([]);

      if (url.endsWith('/applications') && method === 'GET') {
        return jsonResponse([makeApp()]);
      }
      if (url.endsWith('/applications/app-1/stage') && method === 'PATCH') {
        const body = JSON.parse(String(init?.body));
        currentStage = body.stage;
        return jsonResponse({
          application: makeApp(),
          events: [
            {
              id: 'ev-1',
              fromStage: null,
              toStage: 'WISHLIST',
              note: 'Application created',
              createdAt: '2026-12-01T10:00:00Z',
            },
            {
              id: 'ev-2',
              fromStage: 'WISHLIST',
              toStage: currentStage,
              note: body.note ?? null,
              createdAt: '2026-12-02T11:00:00Z',
            },
          ],
        });
      }
      if (url.endsWith('/applications/app-1') && method === 'GET') {
        return jsonResponse({
          application: makeApp(),
          events: [
            {
              id: 'ev-1',
              fromStage: null,
              toStage: 'WISHLIST',
              note: 'Application created',
              createdAt: '2026-12-01T10:00:00Z',
            },
            {
              id: 'ev-2',
              fromStage: 'WISHLIST',
              toStage: currentStage,
              note: null,
              createdAt: '2026-12-02T11:00:00Z',
            },
          ],
        });
      }
      return jsonResponse({ error: 'NOT_FOUND' }, 404);
    });
    globalThis.fetch = fetchMock;

    renderWithRouter(['/app/applications']);

    expect(await screen.findByText('Atlassian')).toBeInTheDocument();

    const stageSelect = screen.getByLabelText('Move Atlassian stage');
    await user.selectOptions(stageSelect, 'INTERVIEW');

    await waitFor(() => {
      const stageCall = fetchMock.mock.calls.find(
        ([u, i]) => String(u).endsWith('/applications/app-1/stage') && i?.method === 'PATCH'
      );
      expect(stageCall).toBeTruthy();
    });

    await user.click(screen.getByRole('button', { name: /Timeline/i }));
    expect(await screen.findByText('Application Event History')).toBeInTheDocument();
    expect(await screen.findByText('Application created')).toBeInTheDocument();
  });

  it('marks notification read and updates notification preferences on NotificationsPage', async () => {
    const user = userEvent.setup();
    let notifRead = false;
    let milestoneEnabled = true;

    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const method = init?.method ?? 'GET';

      if (url.endsWith('/auth/refresh')) return jsonResponse(studentSession);
      if (url.endsWith('/notifications/unread-count')) {
        return jsonResponse({ unreadCount: notifRead ? 0 : 1 });
      }
      if (url.includes('/notifications?')) {
        return jsonResponse({
          unreadCount: notifRead ? 0 : 1,
          page: {
            content: [
              {
                id: 'n-1',
                type: 'APPLICATION_MILESTONE',
                title: 'Interview milestone: Atlassian',
                message: 'Your application moved to INTERVIEW stage.',
                actionUrl: '/app/applications',
                read: notifRead,
                readAt: notifRead ? '2026-12-02T11:10:00Z' : null,
                createdAt: '2026-12-02T11:00:00Z',
              },
            ],
            totalElements: 1,
            totalPages: 1,
            number: 0,
            size: 30,
          },
        });
      }
      if (url.endsWith('/notifications/n-1/read') && method === 'PATCH') {
        notifRead = true;
        return jsonResponse({
          id: 'n-1',
          type: 'APPLICATION_MILESTONE',
          title: 'Interview milestone: Atlassian',
          message: 'Your application moved to INTERVIEW stage.',
          actionUrl: '/app/applications',
          read: true,
          readAt: '2026-12-02T11:10:00Z',
          createdAt: '2026-12-02T11:00:00Z',
        });
      }
      if (url.endsWith('/notifications/preferences') && method === 'GET') {
        return jsonResponse({
          inAppEnabled: true,
          streakRemindersEnabled: true,
          milestoneAlertsEnabled: milestoneEnabled,
          applicationRemindersEnabled: true,
          syllabusUpdatesEnabled: true,
        });
      }
      if (url.endsWith('/notifications/preferences') && method === 'PATCH') {
        const body = JSON.parse(String(init?.body));
        milestoneEnabled = body.milestoneAlertsEnabled;
        return jsonResponse(body);
      }
      return jsonResponse({ error: 'NOT_FOUND' }, 404);
    });
    globalThis.fetch = fetchMock;

    renderWithRouter(['/app/notifications']);

    expect(await screen.findByText('Interview milestone: Atlassian')).toBeInTheDocument();
    expect(screen.getByText('1 unread')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /^Mark Read$/i }));
    await waitFor(() => {
      expect(screen.getByText('0 unread')).toBeInTheDocument();
    });

    const toggle = screen.getByLabelText('Topic & Readiness Milestones');
    expect(toggle).toBeChecked();
    await user.click(toggle);

    await waitFor(() => {
      const prefPatch = fetchMock.mock.calls.find(
        ([u, i]) => String(u).endsWith('/notifications/preferences') && i?.method === 'PATCH'
      );
      expect(prefPatch).toBeTruthy();
      expect(milestoneEnabled).toBe(false);
    });
  });
});
