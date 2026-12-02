import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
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

describe('PlacementCopilot Phase 1 Frontend Auth & Routing', () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    setAccessToken(null);
    window.localStorage.clear();
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    vi.restoreAllMocks();
  });

  it('renders LandingPage with PlacementCopilot branding and CTAs', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ error: 'UNAUTHORIZED' }), {
        status: 401,
        headers: { 'content-type': 'application/json' },
      })
    );

    renderWithRouter(['/']);

    expect(
      await screen.findByText(/Structured placement preparation from syllabus mastery to job offers/i)
    ).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Get started as a Student/i })).toHaveAttribute(
      'href',
      '/register'
    );
  });

  it('validates login form inputs and authenticates via API', async () => {
    const user = userEvent.setup();
    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) {
        return new Response(JSON.stringify({ error: 'MISSING_REFRESH_TOKEN' }), {
          status: 401,
          headers: { 'content-type': 'application/json' },
        });
      }
      if (url.endsWith('/auth/login')) {
        return new Response(
          JSON.stringify({
            accessToken: 'test-jwt-token',
            tokenType: 'Bearer',
            expiresIn: 900,
            user: {
              id: 'u-1',
              email: 'student@example.com',
              fullName: 'Test Student',
              roles: ['ROLE_STUDENT'],
              active: true,
              emailVerified: true,
              lastLoginAt: null,
              createdAt: '2026-12-01T00:00:00Z',
            },
            emailVerificationDispatch: null,
          }),
          { status: 200, headers: { 'content-type': 'application/json' } }
        );
      }
      if (url.endsWith('/users/me/profile')) {
        return new Response(
          JSON.stringify({
            id: 'p-1',
            userId: 'u-1',
            fullName: 'Test Student',
            email: 'student@example.com',
            emailVerified: true,
            collegeName: 'IIT Test',
            degree: 'B.Tech',
            graduationYear: 2027,
            targetRole: 'Backend Engineer',
            experienceLevel: 'FRESHER',
            dailyStudyMinutesTarget: 120,
            timezone: 'Asia/Kolkata',
            githubUrl: null,
            linkedinUrl: null,
            bio: null,
            onboardingCompleted: false,
            updatedAt: '2026-12-01T00:00:00Z',
          }),
          { status: 200, headers: { 'content-type': 'application/json' } }
        );
      }
      return new Response('{}', { status: 404 });
    });
    globalThis.fetch = fetchMock as typeof fetch;

    renderWithRouter(['/login']);

    const submitBtn = await screen.findByRole('button', { name: /Sign in/i });
    await user.click(submitBtn);

    expect(await screen.findByText(/Enter a valid email address/i)).toBeInTheDocument();
    expect(screen.getByText(/Password is required/i)).toBeInTheDocument();

    await user.type(screen.getByLabelText(/Email/i), 'student@example.com');
    await user.type(screen.getByLabelText(/^Password$/i), 'StrongPass123');
    await user.click(submitBtn);

    expect(await screen.findByText(/Welcome, Test Student/i)).toBeInTheDocument();
    expect(await screen.findByText(/IIT Test/i)).toBeInTheDocument();
  });

  it('validates registration password complexity and password confirmation', async () => {
    const user = userEvent.setup();
    globalThis.fetch = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ error: 'UNAUTHORIZED' }), {
        status: 401,
        headers: { 'content-type': 'application/json' },
      })
    );

    renderWithRouter(['/register']);

    await user.type(await screen.findByLabelText(/Full name/i), 'Aarav');
    await user.type(screen.getByLabelText(/^Email$/i), 'aarav@example.com');
    await user.type(screen.getByLabelText(/^Password$/i), 'weak');
    await user.type(screen.getByLabelText(/Confirm password/i), 'different');
    await user.click(screen.getByRole('button', { name: /Create account/i }));

    expect(await screen.findByText(/Password must be at least 8 characters/i)).toBeInTheDocument();
    expect(screen.getByText(/Passwords do not match/i)).toBeInTheDocument();
  });

  it('redirects unauthenticated users from protected /app route to /login', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ error: 'UNAUTHORIZED' }), {
        status: 401,
        headers: { 'content-type': 'application/json' },
      })
    );

    renderWithRouter(['/app']);

    await waitFor(() => {
      expect(screen.getByText(/Sign in to PlacementCopilot/i)).toBeInTheDocument();
    });
  });

  it('blocks ROLE_STUDENT from accessing /admin and redirects to /app', async () => {
    globalThis.fetch = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) {
        return new Response(
          JSON.stringify({
            accessToken: 'student-jwt',
            tokenType: 'Bearer',
            expiresIn: 900,
            user: {
              id: 'u-1',
              email: 'student@example.com',
              fullName: 'Student Only',
              roles: ['ROLE_STUDENT'],
              active: true,
              emailVerified: true,
              lastLoginAt: null,
              createdAt: '2026-12-01T00:00:00Z',
            },
            emailVerificationDispatch: null,
          }),
          { status: 200, headers: { 'content-type': 'application/json' } }
        );
      }
      if (url.endsWith('/users/me/profile')) {
        return new Response(
          JSON.stringify({
            id: 'p-1',
            userId: 'u-1',
            fullName: 'Student Only',
            email: 'student@example.com',
            emailVerified: true,
            collegeName: null,
            degree: null,
            graduationYear: null,
            targetRole: null,
            experienceLevel: 'FRESHER',
            dailyStudyMinutesTarget: 120,
            timezone: 'Asia/Kolkata',
            githubUrl: null,
            linkedinUrl: null,
            bio: null,
            onboardingCompleted: false,
            updatedAt: '2026-12-01T00:00:00Z',
          }),
          { status: 200, headers: { 'content-type': 'application/json' } }
        );
      }
      return new Response('{}', { status: 404 });
    }) as typeof fetch;

    renderWithRouter(['/admin']);

    expect(await screen.findByText(/Welcome, Student Only/i)).toBeInTheDocument();
  });
});
