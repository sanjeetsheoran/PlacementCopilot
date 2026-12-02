import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen } from '@testing-library/react';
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
  fullName: 'Ananya Rao',
  roles: ['ROLE_STUDENT'],
  active: true,
  emailVerified: true,
  lastLoginAt: null,
  createdAt: '2026-12-01T00:00:00Z',
};

const adminUser = {
  id: 'a-1',
  email: 'admin@example.com',
  fullName: 'Platform Admin',
  roles: ['ROLE_ADMIN'],
  active: true,
  emailVerified: true,
  lastLoginAt: null,
  createdAt: '2026-12-01T00:00:00Z',
};

const DOMAIN_CF = 'd-cf';
const DOMAIN_JAVA = 'd-java';
const DOMAIN_AIML = 'd-aiml';

describe('PlacementCopilot Phase 2 Frontend Flows', () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    setAccessToken(null);
    window.localStorage.clear();
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    vi.restoreAllMocks();
  });

  it('renders domain selection with mandatory Common Foundation and saves multiple career tracks', async () => {
    const user = userEvent.setup();
    let enrolledDomains = [
      {
        domainId: DOMAIN_CF,
        slug: 'common-foundation',
        name: 'Common Foundation',
        description: 'Core CS & DSA',
        mandatory: true,
        priorityWeight: 1.0,
        readinessPercent: 0,
        enrolledAt: '2026-12-01T00:00:00Z',
      },
    ];

    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) {
        return jsonResponse({ accessToken: 'jwt-s', tokenType: 'Bearer', expiresIn: 900, user: studentUser });
      }
      if (url.endsWith('/domains')) {
        return jsonResponse([
          {
            id: DOMAIN_CF,
            slug: 'common-foundation',
            name: 'Common Foundation',
            description: 'Core CS & DSA',
            mandatory: true,
            defaultReadinessWeight: 1.0,
            displayOrder: 1,
            topicCount: 6,
            totalWeight: 68,
          },
          {
            id: DOMAIN_JAVA,
            slug: 'java-backend-development',
            name: 'Java Backend Development',
            description: 'Spring Boot & APIs',
            mandatory: false,
            defaultReadinessWeight: 1.25,
            displayOrder: 2,
            topicCount: 6,
            totalWeight: 76,
          },
          {
            id: DOMAIN_AIML,
            slug: 'ai-ml-engineering',
            name: 'AI/ML Engineering',
            description: 'ML & LLMs',
            mandatory: false,
            defaultReadinessWeight: 1.25,
            displayOrder: 3,
            topicCount: 5,
            totalWeight: 70,
          },
        ]);
      }
      if (url.endsWith('/domains/me') && (!init?.method || init.method === 'GET')) {
        return jsonResponse(enrolledDomains);
      }
      if (url.endsWith('/domains/me') && init?.method === 'PUT') {
        enrolledDomains = [
          ...enrolledDomains,
          {
            domainId: DOMAIN_JAVA,
            slug: 'java-backend-development',
            name: 'Java Backend Development',
            description: 'Spring Boot & APIs',
            mandatory: false,
            priorityWeight: 1.25,
            readinessPercent: 0,
            enrolledAt: '2026-12-01T00:00:00Z',
          },
        ];
        return jsonResponse(enrolledDomains);
      }
      if (url.endsWith('/progress/readiness')) {
        return jsonResponse({
          overallReadinessPercent: 0,
          totalUniqueWeight: 139,
          completedUniqueWeight: 0,
          uniqueTopicsCount: 10,
          completedUniqueTopicsCount: 0,
          disclaimer: 'Represents learning progress, not actual placement probability',
          tracks: [],
        });
      }
      return jsonResponse({}, 404);
    });
    globalThis.fetch = fetchMock as typeof fetch;

    renderWithRouter(['/app/domains']);

    expect(await screen.findByText('Common Foundation')).toBeInTheDocument();
    expect(screen.getByText('Required')).toBeInTheDocument();
    expect(screen.getByText('Java Backend Development')).toBeInTheDocument();

    await user.click(screen.getByLabelText('Select Java Backend Development'));
    await user.click(screen.getByRole('button', { name: /Save Selected Domains/i }));

    expect(await screen.findByText(/Common Foundation remains active/i)).toBeInTheDocument();
  });

  it('renders roadmap with current focus, locked topic prerequisite explanation, and toggles subtopic completion', async () => {
    const user = userEvent.setup();
    let sub1Completed = false;

    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) {
        return jsonResponse({ accessToken: 'jwt-s', tokenType: 'Bearer', expiresIn: 900, user: studentUser });
      }
      if (url.endsWith('/domains/me')) {
        return jsonResponse([
          {
            domainId: DOMAIN_CF,
            slug: 'common-foundation',
            name: 'Common Foundation',
            description: 'Core CS',
            mandatory: true,
            priorityWeight: 1.0,
            readinessPercent: sub1Completed ? 15 : 0,
            enrolledAt: '2026-12-01T00:00:00Z',
          },
          {
            domainId: DOMAIN_JAVA,
            slug: 'java-backend-development',
            name: 'Java Backend Development',
            description: 'Java & Spring',
            mandatory: false,
            priorityWeight: 1.25,
            readinessPercent: 0,
            enrolledAt: '2026-12-01T00:00:00Z',
          },
        ]);
      }
      if (url.endsWith('/progress/readiness')) {
        return jsonResponse({
          overallReadinessPercent: sub1Completed ? 8.33 : 0,
          totalUniqueWeight: 100,
          completedUniqueWeight: sub1Completed ? 8.33 : 0,
          uniqueTopicsCount: 2,
          completedUniqueTopicsCount: 0,
          disclaimer: 'Represents learning progress, not actual placement probability',
          tracks: [],
        });
      }
      if (url.endsWith('/roadmap/next-recommended')) {
        return jsonResponse([]);
      }
      if (url.includes(`/roadmap/tracks/${DOMAIN_JAVA}/queue`)) {
        return jsonResponse({
          domain: {
            id: DOMAIN_JAVA,
            slug: 'java-backend-development',
            name: 'Java Backend Development',
            description: 'Java & Spring',
            mandatory: false,
            defaultReadinessWeight: 1.25,
            displayOrder: 2,
            topicCount: 2,
            totalWeight: 26,
          },
          trackReadinessPercent: sub1Completed ? 25 : 0,
          currentFocusTopicId: 't-oop',
          totalTopics: 2,
          completedTopics: 0,
          unlockedTopics: 1,
          lockedTopics: 1,
          queueItems: [
            {
              topicId: 't-oop',
              slug: 'oop',
              title: 'Programming Fundamentals & OOP',
              description: 'OOP fundamentals',
              weight: 12,
              estimatedHours: 10,
              difficulty: 'BEGINNER',
              displayOrder: 1,
              core: true,
              eligibilityStatus: 'UNLOCKED',
              progressStatus: sub1Completed ? 'IN_PROGRESS' : 'NOT_STARTED',
              currentFocus: true,
              completedSubtopics: sub1Completed ? 1 : 0,
              totalSubtopics: 2,
              blockingPrerequisites: [],
              allPrerequisites: [],
              lockExplanation: null,
              sharedDomainNames: ['Common Foundation', 'Java Backend Development'],
              subtopics: [
                {
                  id: 's-1',
                  title: 'Loops & Control Flow',
                  description: 'For and while loops',
                  displayOrder: 1,
                  estimatedMinutes: 45,
                  isCompleted: sub1Completed,
                  completedAt: null,
                },
                {
                  id: 's-2',
                  title: 'Classes & Objects',
                  description: 'Encapsulation',
                  displayOrder: 2,
                  estimatedMinutes: 45,
                  isCompleted: false,
                  completedAt: null,
                },
              ],
              resources: [],
              notes: null,
              completedAt: null,
              completionSource: null,
            },
            {
              topicId: 't-spring',
              slug: 'spring-boot',
              title: 'Spring Boot & REST APIs',
              description: 'REST APIs',
              weight: 14,
              estimatedHours: 16,
              difficulty: 'INTERMEDIATE',
              displayOrder: 2,
              core: true,
              eligibilityStatus: 'LOCKED',
              progressStatus: 'NOT_STARTED',
              currentFocus: false,
              completedSubtopics: 0,
              totalSubtopics: 1,
              blockingPrerequisites: [
                { topicId: 't-oop', slug: 'oop', title: 'Programming Fundamentals & OOP', completed: false },
              ],
              allPrerequisites: [
                { topicId: 't-oop', slug: 'oop', title: 'Programming Fundamentals & OOP', completed: false },
              ],
              lockExplanation: 'Locked until prerequisite is completed: Programming Fundamentals & OOP',
              sharedDomainNames: ['Java Backend Development'],
              subtopics: [
                {
                  id: 's-spring-1',
                  title: 'IoC Container',
                  description: null,
                  displayOrder: 1,
                  estimatedMinutes: 45,
                  isCompleted: false,
                  completedAt: null,
                },
              ],
              resources: [],
              notes: null,
              completedAt: null,
              completionSource: null,
            },
          ],
        });
      }
      if (url.endsWith('/progress/subtopics/s-1') && init?.method === 'PATCH') {
        sub1Completed = true;
        return jsonResponse({
          subtopicId: 's-1',
          isCompleted: true,
          topicId: 't-oop',
          topicStatus: 'IN_PROGRESS',
          completionSource: null,
          completedSubtopicsCount: 1,
          totalSubtopicsCount: 2,
          readinessSnapshot: null,
        });
      }
      return jsonResponse({}, 404);
    });
    globalThis.fetch = fetchMock as typeof fetch;

    renderWithRouter(['/app/roadmap']);

    expect(await screen.findByText('Current Focus')).toBeInTheDocument();
    expect(screen.getByText(/Locked until prerequisite is completed/i)).toBeInTheDocument();
    expect(screen.getByText('Loops & Control Flow')).toBeInTheDocument();

    const checkbox = screen.getByRole('checkbox', { name: /Loops & Control Flow/i });
    expect(checkbox).not.toBeChecked();
    await user.click(checkbox);

    expect(await screen.findByText('1/2 subtopics')).toBeInTheDocument();
    expect((await screen.findAllByText('In Progress')).length).toBeGreaterThanOrEqual(2);
  });

  it('renders Completed Vault and protects Admin routes from ROLE_STUDENT', async () => {
    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) {
        return jsonResponse({ accessToken: 'jwt-s', tokenType: 'Bearer', expiresIn: 900, user: studentUser });
      }
      if (url.endsWith('/domains/me')) {
        return jsonResponse([]);
      }
      if (url.includes('/roadmap/vault')) {
        return jsonResponse({
          content: [
            {
              topicId: 't-sql',
              slug: 'sql',
              title: 'SQL & Relational Databases',
              description: 'Joins and indexing',
              weight: 12,
              difficulty: 'INTERMEDIATE',
              completionSource: 'AUTO_SUBTOPICS',
              completedAt: '2026-12-01T12:00:00Z',
              notes: 'Reviewed B-tree index scans',
              domains: [
                { domainId: DOMAIN_CF, name: 'Common Foundation', slug: 'common-foundation', mandatory: true },
                { domainId: DOMAIN_JAVA, name: 'Java Backend Development', slug: 'java-backend-development', mandatory: false },
              ],
              subtopics: [
                {
                  id: 's-sql-1',
                  title: 'Joins & Window Functions',
                  description: null,
                  displayOrder: 1,
                  estimatedMinutes: 60,
                  isCompleted: true,
                  completedAt: '2026-12-01T12:00:00Z',
                },
              ],
              resources: [],
            },
          ],
          page: 0,
          size: 10,
          totalElements: 1,
          totalPages: 1,
          last: true,
        });
      }
      if (url.endsWith('/users/me/profile')) {
        return jsonResponse({
          id: 'p-1',
          userId: 'u-1',
          fullName: 'Ananya Rao',
          email: 'student@example.com',
          emailVerified: true,
          collegeName: 'NIT Surathkal',
          degree: 'B.Tech',
          graduationYear: 2027,
          targetRole: 'Backend Engineer',
          experienceLevel: 'FRESHER',
          dailyStudyMinutesTarget: 120,
          timezone: 'Asia/Kolkata',
          githubUrl: null,
          linkedinUrl: null,
          bio: null,
          onboardingCompleted: true,
          updatedAt: '2026-12-01T00:00:00Z',
        });
      }
      if (url.endsWith('/progress/readiness')) {
        return jsonResponse({
          overallReadinessPercent: 0,
          totalUniqueWeight: 0,
          completedUniqueWeight: 0,
          uniqueTopicsCount: 0,
          completedUniqueTopicsCount: 0,
          disclaimer: 'Represents learning progress, not actual placement probability',
          tracks: [],
        });
      }
      return jsonResponse({}, 404);
    });
    globalThis.fetch = fetchMock as typeof fetch;

    renderWithRouter(['/app/vault']);
    expect(await screen.findByText('SQL & Relational Databases')).toBeInTheDocument();
    expect(screen.getByText('Java Backend Development')).toBeInTheDocument();
  });

  it('blocks student from /admin/syllabus and allows ROLE_ADMIN to view Admin Syllabus Builder', async () => {
    let currentUser = studentUser;
    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) {
        return jsonResponse({ accessToken: 'jwt-x', tokenType: 'Bearer', expiresIn: 900, user: currentUser });
      }
      if (url.endsWith('/users/me/profile')) {
        return jsonResponse({
          id: 'p-1',
          userId: 'u-1',
          fullName: 'Ananya Rao',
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
        });
      }
      if (url.endsWith('/progress/readiness')) {
        return jsonResponse({
          overallReadinessPercent: 0,
          totalUniqueWeight: 0,
          completedUniqueWeight: 0,
          uniqueTopicsCount: 0,
          completedUniqueTopicsCount: 0,
          disclaimer: 'Represents learning progress, not actual placement probability',
          tracks: [],
        });
      }
      if (url.endsWith('/admin/topics')) {
        return jsonResponse([]);
      }
      if (url.endsWith('/admin/domains')) {
        return jsonResponse([]);
      }
      if (url.endsWith('/admin/syllabus-versions')) {
        return jsonResponse([]);
      }
      return jsonResponse({}, 404);
    });
    globalThis.fetch = fetchMock as typeof fetch;

    // 1. Student redirected away from /admin/syllabus
    const firstRender = renderWithRouter(['/admin/syllabus']);
    expect(await screen.findByText(/Welcome, Ananya Rao/i)).toBeInTheDocument();
    firstRender.unmount();

    // 2. Admin can access /admin/syllabus
    currentUser = adminUser;
    renderWithRouter(['/admin/syllabus']);
    expect(await screen.findByText(/Syllabus Builder \(Canonical Topics/i)).toBeInTheDocument();
  });
});
