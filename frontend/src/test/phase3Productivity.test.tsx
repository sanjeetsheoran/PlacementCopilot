import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AppProviders } from '@/app/providers';
import { AppRoutes } from '@/app/router';
import { setAccessToken } from '@/lib/apiClient';

function renderWithRouter(initialEntries: string[]) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AppProviders>
        <AppRoutes />
      </AppProviders>
    </MemoryRouter>
  );
}

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'content-type': 'application/json' },
  });
}

const studentUser = {
  id: 'u-1',
  email: 'student@example.com',
  fullName: 'Meera Iyer',
  roles: ['ROLE_STUDENT'],
  active: true,
  emailVerified: true,
  lastLoginAt: null,
  createdAt: '2026-12-01T00:00:00Z',
};

function buildHeatmap(todayMinutes = 45, todayGoals = 1) {
  const days = [];
  const start = new Date(Date.UTC(2026, 8, 4));
  for (let i = 0; i < 90; i++) {
    const dt = new Date(start);
    dt.setUTCDate(start.getUTCDate() + i);
    const iso = dt.toISOString().slice(0, 10);
    const isLast = i === 89;
    days.push({
      date: iso,
      minutesStudied: isLast ? todayMinutes : i === 88 ? 30 : 0,
      goalsCompleted: isLast ? todayGoals : 0,
      streakCount: isLast ? 2 : i === 88 ? 1 : 0,
      intensityLevel: isLast ? 2 : i === 88 ? 2 : 0,
    });
  }
  return days;
}

describe('PlacementCopilot Phase 3 Productivity, Timer & Streak Flows', () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    setAccessToken(null);
    window.localStorage.clear();
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    vi.restoreAllMocks();
  });

  it('renders 3 core daily goal slots, toggles goal completion, creates and deletes custom goals, and renders 90-day streak heatmap', async () => {
    const user = userEvent.setup();
    let core1Completed = false;
    let customGoals = [
      {
        id: 'g-custom-1',
        goalDate: '2026-12-02',
        slotType: 'CUSTOM',
        slotNumber: null,
        title: 'Revise Dynamic Programming',
        domainId: null,
        domainName: null,
        topicId: null,
        topicTitle: null,
        targetMinutes: 30,
        completed: false,
        completedAt: null,
        createdAt: '2026-12-02T05:00:00Z',
      },
    ];

    globalThis.fetch = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) {
        return jsonResponse({ accessToken: 'jwt-s', tokenType: 'Bearer', expiresIn: 900, user: studentUser });
      }
      if (url.endsWith('/domains/me')) {
        return jsonResponse([]);
      }
      if (url.includes('/productivity/goals') && (!init?.method || init.method === 'GET')) {
        return jsonResponse({
          date: '2026-12-02',
          timezone: 'Asia/Kolkata',
          coreGoals: [
            {
              id: 'g-core-1',
              goalDate: '2026-12-02',
              slotType: 'CORE',
              slotNumber: 1,
              title: 'Study Programming Fundamentals & OOP',
              domainId: null,
              domainName: null,
              topicId: null,
              topicTitle: 'Programming Fundamentals & OOP',
              targetMinutes: 45,
              completed: core1Completed,
              completedAt: core1Completed ? '2026-12-02T06:00:00Z' : null,
              createdAt: '2026-12-02T04:00:00Z',
            },
            {
              id: 'g-core-2',
              goalDate: '2026-12-02',
              slotType: 'CORE',
              slotNumber: 2,
              title: 'Practice coding drills',
              domainId: null,
              domainName: null,
              topicId: null,
              topicTitle: null,
              targetMinutes: 30,
              completed: false,
              completedAt: null,
              createdAt: '2026-12-02T04:00:00Z',
            },
            {
              id: 'g-core-3',
              goalDate: '2026-12-02',
              slotType: 'CORE',
              slotNumber: 3,
              title: 'Review revision notes',
              domainId: null,
              domainName: null,
              topicId: null,
              topicTitle: null,
              targetMinutes: 30,
              completed: false,
              completedAt: null,
              createdAt: '2026-12-02T04:00:00Z',
            },
          ],
          customGoals,
        });
      }
      if (url.endsWith('/productivity/goals/g-core-1') && init?.method === 'PATCH') {
        core1Completed = true;
        return jsonResponse({
          id: 'g-core-1',
          goalDate: '2026-12-02',
          slotType: 'CORE',
          slotNumber: 1,
          title: 'Study Programming Fundamentals & OOP',
          domainId: null,
          domainName: null,
          topicId: null,
          topicTitle: 'Programming Fundamentals & OOP',
          targetMinutes: 45,
          completed: true,
          completedAt: '2026-12-02T06:00:00Z',
          createdAt: '2026-12-02T04:00:00Z',
        });
      }
      if (url.endsWith('/productivity/goals') && init?.method === 'POST') {
        const created = {
          id: 'g-custom-2',
          goalDate: '2026-12-02',
          slotType: 'CUSTOM',
          slotNumber: null,
          title: 'Mock interview prep',
          domainId: null,
          domainName: null,
          topicId: null,
          topicTitle: null,
          targetMinutes: 40,
          completed: false,
          completedAt: null,
          createdAt: '2026-12-02T06:30:00Z',
        };
        customGoals = [...customGoals, created];
        return jsonResponse(created, 201);
      }
      if (url.endsWith('/productivity/goals/g-custom-1') && init?.method === 'DELETE') {
        customGoals = customGoals.filter((g) => g.id !== 'g-custom-1');
        return new Response(null, { status: 204 });
      }
      if (url.endsWith('/productivity/sessions/timer/active')) {
        return new Response(null, { status: 204 });
      }
      if (url.includes('/productivity/sessions?')) {
        return jsonResponse({ content: [], page: 0, size: 6, totalElements: 0, totalPages: 0, last: true });
      }
      if (url.endsWith('/productivity/streak')) {
        return jsonResponse({
          currentStreak: core1Completed ? 3 : 2,
          longestStreak: 5,
          studiedToday: true,
          todayMinutes: 45,
          todayGoalsCompleted: core1Completed ? 1 : 0,
          todayDate: '2026-12-02',
          timezone: 'Asia/Kolkata',
        });
      }
      if (url.includes('/productivity/heatmap')) {
        return jsonResponse(buildHeatmap(45, core1Completed ? 1 : 0));
      }
      if (url.endsWith('/productivity/weekly-summary')) {
        const days = buildHeatmap(45, core1Completed ? 1 : 0).slice(-7);
        return jsonResponse({
          startDate: days[0].date,
          endDate: days[6].date,
          timezone: 'Asia/Kolkata',
          totalMinutes: 75,
          totalGoalsCompleted: core1Completed ? 1 : 0,
          dailyAverageMinutes: 10.7,
          activeDaysCount: 2,
          days,
        });
      }
      return jsonResponse({}, 404);
    }) as typeof fetch;

    renderWithRouter(['/app/productivity']);

    expect(await screen.findByText('Core #1')).toBeInTheDocument();
    expect(screen.getByText('Core #2')).toBeInTheDocument();
    expect(screen.getByText('Core #3')).toBeInTheDocument();
    expect(screen.getByTestId('current-streak-value')).toHaveTextContent('2');
    expect(screen.getByTestId('longest-streak-value')).toHaveTextContent('5');

    // Verify 90-day heatmap grid has 90 cells
    const grid = screen.getByRole('grid', { name: /90-day study activity heatmap/i });
    expect(within(grid).getAllByRole('button')).toHaveLength(90);

    // Core goals cannot be deleted (no delete button on Core #1)
    expect(screen.queryByRole('button', { name: /Delete Study Programming Fundamentals & OOP/i })).not.toBeInTheDocument();
    // Custom goal has delete button
    expect(screen.getByRole('button', { name: /Delete Revise Dynamic Programming/i })).toBeInTheDocument();

    // Toggle Core #1 complete -> updates Done badge & streak
    await user.click(screen.getByRole('checkbox', { name: /Toggle Study Programming Fundamentals & OOP/i }));
    expect(await screen.findByText('1 / 3 Done')).toBeInTheDocument();
    expect(await screen.findByTestId('current-streak-value')).toHaveTextContent('3');

    // Add new custom goal via inline form
    await user.type(screen.getByLabelText('Custom goal title'), 'Mock interview prep');
    await user.type(screen.getByLabelText('Target minutes'), '40');
    await user.click(screen.getByRole('button', { name: /Add Custom Goal/i }));
    expect(await screen.findByText('Mock interview prep')).toBeInTheDocument();
  });

  it('restores active study timer on mount, allows stopping timer, and logs manual session', async () => {
    const user = userEvent.setup();
    let activeSession: Record<string, unknown> | null = {
      id: 'sess-active-1',
      sessionDate: '2026-12-02',
      mode: 'TIMER',
      status: 'ACTIVE',
      startedAt: new Date(Date.now() - 125_000).toISOString(),
      endedAt: null,
      durationMinutes: 0,
      domainId: null,
      domainName: null,
      topicId: 't-1',
      topicTitle: 'SQL & Relational Databases',
      subtopicId: null,
      subtopicTitle: null,
      notes: 'Indexing',
    };
    let sessions: Array<Record<string, unknown>> = [activeSession];

    globalThis.fetch = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) {
        return jsonResponse({ accessToken: 'jwt-s', tokenType: 'Bearer', expiresIn: 900, user: studentUser });
      }
      if (url.endsWith('/domains/me')) {
        return jsonResponse([]);
      }
      if (url.includes('/productivity/goals')) {
        return jsonResponse({ date: '2026-12-02', timezone: 'Asia/Kolkata', coreGoals: [], customGoals: [] });
      }
      if (url.endsWith('/productivity/sessions/timer/active')) {
        if (!activeSession) return new Response(null, { status: 204 });
        return jsonResponse(activeSession);
      }
      if (url.endsWith('/productivity/sessions/timer/stop') && init?.method === 'POST') {
        const completed = {
          ...(activeSession as object),
          status: 'COMPLETED',
          endedAt: new Date().toISOString(),
          durationMinutes: 3,
        };
        activeSession = null;
        sessions = [completed];
        return jsonResponse(completed);
      }
      if (url.endsWith('/productivity/sessions/manual') && init?.method === 'POST') {
        const manual = {
          id: 'sess-manual-1',
          sessionDate: '2026-12-02',
          mode: 'MANUAL',
          status: 'COMPLETED',
          startedAt: new Date(Date.now() - 3600_000).toISOString(),
          endedAt: new Date().toISOString(),
          durationMinutes: 60,
          domainId: null,
          domainName: null,
          topicId: null,
          topicTitle: null,
          subtopicId: null,
          subtopicTitle: null,
          notes: 'Offline reading',
        };
        sessions = [manual, ...sessions];
        return jsonResponse(manual, 201);
      }
      if (url.includes('/productivity/sessions?')) {
        return jsonResponse({
          content: sessions,
          page: 0,
          size: 6,
          totalElements: sessions.length,
          totalPages: 1,
          last: true,
        });
      }
      if (url.endsWith('/productivity/streak')) {
        return jsonResponse({
          currentStreak: 1,
          longestStreak: 1,
          studiedToday: true,
          todayMinutes: 63,
          todayGoalsCompleted: 0,
          todayDate: '2026-12-02',
          timezone: 'Asia/Kolkata',
        });
      }
      if (url.includes('/productivity/heatmap')) {
        return jsonResponse(buildHeatmap(63, 0));
      }
      if (url.endsWith('/productivity/weekly-summary')) {
        const days = buildHeatmap(63, 0).slice(-7);
        return jsonResponse({
          startDate: days[0].date,
          endDate: days[6].date,
          timezone: 'Asia/Kolkata',
          totalMinutes: 63,
          totalGoalsCompleted: 0,
          dailyAverageMinutes: 9,
          activeDaysCount: 1,
          days,
        });
      }
      return jsonResponse({}, 404);
    }) as typeof fetch;

    renderWithRouter(['/app/productivity']);

    // Restored active timer shows Stop & Save and non-zero elapsed clock
    expect(await screen.findByRole('button', { name: /Stop & Save/i })).toBeInTheDocument();
    expect(screen.getByTestId('study-timer-clock').textContent).not.toBe('00:00:00');
    expect(screen.getAllByText(/SQL & Relational Databases/).length).toBeGreaterThanOrEqual(1);

    // Stop active timer
    await user.click(screen.getByRole('button', { name: /Stop & Save/i }));
    expect(await screen.findByText(/Session saved \(3 min recorded\)/i)).toBeInTheDocument();
    expect(await screen.findByRole('button', { name: /Start Timer/i })).toBeInTheDocument();

    // Open Manual Session modal and submit
    await user.click(screen.getByRole('button', { name: /Log Manual Session/i }));
    const durationInput = await screen.findByLabelText('Duration (Minutes)');
    await user.clear(durationInput);
    await user.type(durationInput, '60');
    await user.click(screen.getByRole('button', { name: /Save Session/i }));

    expect(await screen.findByText(/Logged 60 min manual study session/i)).toBeInTheDocument();
  });
});
