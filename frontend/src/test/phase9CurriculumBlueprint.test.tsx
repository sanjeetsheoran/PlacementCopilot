import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen, within } from '@testing-library/react';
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

const baseTopicDetail = {
  topicId: 'top-dsa',
  slug: 'data-structures-algorithms',
  title: 'Data Structures & Algorithms',
  description: 'Arrays, trees, graphs, DP, and complexity analysis.',
  weight: 18,
  estimatedHours: 24,
  difficulty: 'INTERMEDIATE',
  eligibilityStatus: 'UNLOCKED',
  progressStatus: 'IN_PROGRESS',
  currentFocus: true,
  completedSubtopics: 1,
  totalSubtopics: 2,
  blockingPrerequisites: [],
  allPrerequisites: [],
  lockExplanation: null,
  enrolledDomainsContainingTopic: [
    { domainId: 'd-cf', name: 'Common Foundation', slug: 'common-foundation', mandatory: true },
  ],
  subtopics: [
    {
      id: 'sub-1',
      title: 'Arrays, Strings & Sliding Window',
      description: 'Two pointers and frequency maps.',
      displayOrder: 1,
      estimatedMinutes: 60,
      isCompleted: true,
      completedAt: '2026-12-01T10:00:00Z',
    },
    {
      id: 'sub-2',
      title: 'Binary Search on Answer & Rotated Arrays',
      description: 'Monotonic predicates and lower/upper bounds.',
      displayOrder: 2,
      estimatedMinutes: 75,
      isCompleted: false,
      completedAt: null,
    },
  ],
  resources: [
    {
      id: 'res-vid',
      subtopicId: null,
      title: 'MIT 6.006 Algorithms Lectures',
      resourceType: 'VIDEO',
      url: 'https://ocw.mit.edu/courses/6-006-introduction-to-algorithms-spring-2020/',
      difficulty: 'INTERMEDIATE',
      displayOrder: 1,
    },
    {
      id: 'res-doc',
      subtopicId: null,
      title: 'CP-Algorithms Reference',
      resourceType: 'DOCUMENTATION',
      url: 'https://cp-algorithms.com/',
      difficulty: 'INTERMEDIATE',
      displayOrder: 2,
    },
    {
      id: 'res-prac',
      subtopicId: null,
      title: 'NeetCode 150 Roadmap',
      resourceType: 'PRACTICE',
      url: 'https://neetcode.io/roadmap',
      difficulty: 'INTERMEDIATE',
      displayOrder: 3,
    },
  ],
  notes: 'Focus on invariant proof before coding.',
  completedAt: null,
  completionSource: null,
};

const sampleBlueprint = {
  topicId: 'top-dsa',
  topicTitle: 'Data Structures & Algorithms',
  overviewAndWhyItMatters:
    'Core algorithmic patterns evaluate problem decomposition and asymptotic efficiency under interview pressure.',
  stepByStepPlan: [
    {
      phaseLabel: 'Phase 1: Window & Prefix Invariants',
      focusSubtopics: ['Arrays, Strings & Sliding Window'],
      actionableTasks: ['Master fixed vs variable window templates'],
      estimatedDuration: '3 days',
    },
  ],
  mustKnowConcepts: ['Monotonic binary search predicate', 'Amortized O(1) hash operations'],
  practiceAndMiniProject: 'Complete 12 timed pattern drills across sliding window and binary search.',
  topInterviewQuestions: [
    {
      question: 'Why does binary search on answer require monotonicity?',
      answerHint: 'A monotonic true/false boundary lets you safely discard half of the search range.',
    },
  ],
  citedSourceIds: ['SRC-1'],
  verifiedCitations: [
    {
      sourceId: 'SRC-1',
      documentId: 'doc-1',
      documentTitle: 'DSA Interview Patterns Playbook',
      chunkIndex: 0,
      snippet: 'Maintain window validity with shrink-while-invalid invariants for O(n) execution.',
      similarity: 0.91,
    },
  ],
  modelUsed: 'gemini-2.5-flash',
  userNotes: null as string | null,
  generatedAt: '2026-12-02T12:00:00Z',
  updatedAt: '2026-12-02T12:00:00Z',
};

describe('Curriculum Resources Grouping, Persisted Study Blueprint & V12 Flows', () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    setAccessToken(null);
    window.localStorage.clear();
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    vi.restoreAllMocks();
  });

  it('groups resources by medium, generates Study Blueprint, and persists personal revision notes', async () => {
    const user = userEvent.setup();
    window.localStorage.setItem('placementcopilot_refresh_token', 'rt-blueprint');
    let savedBlueprint: typeof sampleBlueprint | null = null;
    let persistedNotes: string | null = null;

    globalThis.fetch = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) {
        return jsonResponse({
          accessToken: 'at-blueprint',
          refreshToken: 'rt-blueprint',
          user: studentUser,
        });
      }
      if (url.endsWith('/roadmap/topics/top-dsa')) {
        return jsonResponse(baseTopicDetail);
      }
      if (url.endsWith('/ai/roadmap/topics/top-dsa/study-blueprint') && (!init?.method || init.method === 'GET')) {
        return savedBlueprint ? jsonResponse(savedBlueprint) : new Response(null, { status: 204 });
      }
      if (url.endsWith('/ai/roadmap/topics/top-dsa/study-blueprint') && init?.method === 'POST') {
        savedBlueprint = { ...sampleBlueprint };
        return jsonResponse(savedBlueprint);
      }
      if (url.endsWith('/ai/roadmap/topics/top-dsa/study-blueprint/notes') && init?.method === 'PUT') {
        const body = JSON.parse(String(init.body || '{}')) as { notes?: string };
        persistedNotes = body.notes ?? null;
        savedBlueprint = { ...(savedBlueprint ?? sampleBlueprint), userNotes: persistedNotes };
        return jsonResponse(savedBlueprint);
      }
      return jsonResponse({ message: `Unhandled ${url}` }, 404);
    }) as typeof fetch;

    render(
      <MemoryRouter initialEntries={['/app/roadmap/topics/top-dsa']}>
        <AppProviders>
          <AppRoutes />
        </AppProviders>
      </MemoryRouter>
    );

    expect(await screen.findByText('Data Structures & Algorithms')).toBeInTheDocument();
    expect(screen.getByTestId('resource-group-videos')).toHaveTextContent('MIT 6.006 Algorithms Lectures');
    expect(screen.getByTestId('resource-group-docs')).toHaveTextContent('CP-Algorithms Reference');
    expect(screen.getByTestId('resource-group-practice')).toHaveTextContent('NeetCode 150 Roadmap');

    await user.click(await screen.findByRole('button', { name: /Generate AI \+ RAG Study Blueprint/i }));

    expect(await screen.findByTestId('topic-study-blueprint')).toBeInTheDocument();
    expect(screen.getByText('Phase 1: Window & Prefix Invariants')).toBeInTheDocument();
    expect(screen.getByTestId('blueprint-rag-citations')).toHaveTextContent('DSA Interview Patterns Playbook');

    // Save personal revision notes inside the blueprint panel
    const notesBox = screen.getByLabelText(/My Revision Notes/i);
    await user.type(notesBox, 'Verify monotonic predicate bounds on edge cases.');
    await user.click(screen.getByRole('button', { name: /Save Notes/i }));

    expect(
      await within(screen.getByTestId('blueprint-revision-notes')).findByText('Saved')
    ).toBeInTheDocument();
    expect(persistedNotes).toBe('Verify monotonic predicate bounds on edge cases.');
  });

  it('auto-loads an already saved blueprint and personal notes on mount with Regenerate Blueprint button', async () => {
    window.localStorage.setItem('placementcopilot_refresh_token', 'rt-saved');

    globalThis.fetch = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) {
        return jsonResponse({
          accessToken: 'at-saved',
          refreshToken: 'rt-saved',
          user: studentUser,
        });
      }
      if (url.endsWith('/roadmap/topics/top-dsa')) {
        return jsonResponse(baseTopicDetail);
      }
      if (url.endsWith('/ai/roadmap/topics/top-dsa/study-blueprint')) {
        return jsonResponse({
          ...sampleBlueprint,
          userNotes: 'Previously saved sliding window note.',
        });
      }
      return jsonResponse({ message: `Unhandled ${url}` }, 404);
    }) as typeof fetch;

    render(
      <MemoryRouter initialEntries={['/app/roadmap/topics/top-dsa']}>
        <AppProviders>
          <AppRoutes />
        </AppProviders>
      </MemoryRouter>
    );

    expect(await screen.findByTestId('topic-study-blueprint')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Regenerate Blueprint/i })).toBeInTheDocument();
    expect(screen.getByLabelText(/My Revision Notes/i)).toHaveValue('Previously saved sliding window note.');
  });

  it('shows Saved Analysis History & Study in Roadmap links on ResumesPage', async () => {
    window.localStorage.setItem('placementcopilot_refresh_token', 'rt-res');

    globalThis.fetch = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) {
        return jsonResponse({ accessToken: 'at-res', refreshToken: 'rt-res', user: studentUser });
      }
      if (url.endsWith('/resumes')) {
        return jsonResponse([
          {
            id: 'res-1',
            originalFilename: 'ananya_cv.pdf',
            contentType: 'application/pdf',
            fileSizeBytes: 12000,
            primary: true,
            textLength: 400,
            createdAt: '2026-12-01T00:00:00Z',
            updatedAt: '2026-12-01T00:00:00Z',
          },
        ]);
      }
      if (url.endsWith('/resumes/res-1')) {
        return jsonResponse({
          summary: {
            id: 'res-1',
            originalFilename: 'ananya_cv.pdf',
            contentType: 'application/pdf',
            fileSizeBytes: 12000,
            primary: true,
            textLength: 400,
            createdAt: '2026-12-01T00:00:00Z',
            updatedAt: '2026-12-01T00:00:00Z',
          },
          extractedTextPreview: 'Java, Spring Boot',
          atsAnalyses: [
            {
              id: 'ats-1',
              resumeId: 'res-1',
              targetRole: 'Java Backend Engineer',
              atsScore: 81,
              overallScore: 83,
              strengths: ['Good backend stack'],
              weaknesses: ['Improve SQL Indexing'],
              missingSections: [],
              bulletImprovements: [],
              recommendedKeywords: ['Spring Security'],
              sectionFeedback: [],
              recommendedTopics: [
                {
                  topicId: 'top-sql',
                  slug: 'sql-relational-databases',
                  title: 'SQL & Relational Databases',
                  domainName: 'Common Foundation',
                },
              ],
              gapTopicMatches: [],
              modelUsed: 'gemini-2.5-pro',
              createdAt: '2026-12-02T09:00:00Z',
            },
          ],
          jdMatches: [],
        });
      }
      if (url.endsWith('/resumes/analyses')) {
        return jsonResponse([
          {
            id: 'ats-1',
            resumeId: 'res-1',
            resumeFilename: 'ananya_cv.pdf',
            analysisType: 'GENERAL_REVIEW',
            targetRole: 'Java Backend Engineer',
            companyName: null,
            overallScore: 83,
            matchPercentage: null,
            modelUsed: 'gemini-2.5-pro',
            createdAt: '2026-12-02T09:00:00Z',
            atsAnalysis: null,
            jdMatch: null,
          },
        ]);
      }
      return jsonResponse({ message: `Unhandled ${url}` }, 404);
    }) as typeof fetch;

    render(
      <MemoryRouter initialEntries={['/app/resumes']}>
        <AppProviders>
          <AppRoutes />
        </AppProviders>
      </MemoryRouter>
    );

    expect(await screen.findByTestId('ats-recommended-topics')).toHaveTextContent('SQL & Relational Databases');
    expect(screen.getByTestId('ats-recommended-topics')).toHaveTextContent('Study in Roadmap');
    expect(screen.getByTestId('resume-analysis-history')).toHaveTextContent('ananya_cv.pdf');
  });

  it('sends previousTurns in multi-turn MockInterviewView and displays Final Interview Readiness Scorecard', async () => {
    const user = userEvent.setup();
    window.localStorage.setItem('placementcopilot_refresh_token', 'rt-int');
    let submittedSecondTurnHasPreviousTurns = false;

    globalThis.fetch = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) {
        return jsonResponse({ accessToken: 'at-int', refreshToken: 'rt-int', user: studentUser });
      }
      if (url.endsWith('/domains/me')) {
        return jsonResponse([
          { domainId: 'd-cf', slug: 'common-foundation', name: 'Common Foundation', mandatory: true, readinessWeight: 1, enrolledAt: '2026-12-01T00:00:00Z', readinessPercent: 50, totalTopics: 6, completedTopics: 3 },
        ]);
      }
      if (url.endsWith('/domains/d-cf/syllabus')) {
        return jsonResponse({
          domain: { id: 'd-cf', slug: 'common-foundation', name: 'Common Foundation', description: '', mandatory: true, defaultReadinessWeight: 1, displayOrder: 1, topicCount: 1, totalWeight: 10 },
          topics: [{ id: 'top-sql', slug: 'sql', title: 'SQL & Databases', description: '', weight: 10, estimatedHours: 10, difficulty: 'INTERMEDIATE', displayOrder: 1, core: true, prerequisiteTopicIds: [], subtopics: [], resources: [] }],
        });
      }
      if (url.endsWith('/ai/quota') || url.includes('/ai/evaluations')) {
        return jsonResponse(url.includes('/ai/evaluations') ? { content: [], page: 0, size: 5, totalElements: 0, totalPages: 0, first: true, last: true } : []);
      }
      if (url.endsWith('/ai/sessions?type=STUDY_ASSISTANT&page=0&size=20')) {
        return jsonResponse({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0, first: true, last: true });
      }
      if (url.endsWith('/ai/mock-interviews') && init?.method === 'POST') {
        return jsonResponse({
          session: { id: 'int-1', sessionType: 'MOCK_INTERVIEW', domainId: 'd-cf', domainName: 'Common Foundation', topicId: null, topicTitle: null, title: 'Mock Interview', status: 'ACTIVE', createdAt: '2026-12-02T10:00:00Z', updatedAt: '2026-12-02T10:00:00Z' },
          difficulty: 'INTERMEDIATE',
          targetRole: 'Software Engineer',
          totalQuestions: 2,
          currentQuestionNumber: 1,
          question: 'Question 1: Explain B-Tree indexing.',
          expectedFocusAreas: ['Balanced tree'],
          hintsAvailable: [],
        }, 201);
      }
      if (url.endsWith('/ai/mock-interviews/int-1/answer') && init?.method === 'POST') {
        const body = JSON.parse(String(init.body || '{}')) as { previousTurns?: unknown[] };
        if (body.previousTurns && body.previousTurns.length === 1) {
          submittedSecondTurnHasPreviousTurns = true;
          return jsonResponse({
            sessionId: 'int-1',
            evaluation: {
              id: 'ev-2',
              sessionId: 'int-1',
              topicId: null,
              topicTitle: null,
              evaluationType: 'MOCK_INTERVIEW_ANSWER',
              questionText: 'Question 2: Follow-up',
              userAnswer: 'Second detailed answer.',
              overallScore: 90,
              rubricScores: { accuracy: 23, completeness: 22, clarity: 23, depth: 22 },
              strengths: ['Strong depth'],
              gaps: ['Mention write overhead'],
              idealAnswerOutline: 'Composite index column order',
              followUpQuestion: 'Done',
              modelUsed: 'gemini-2.5-flash',
              createdAt: '2026-12-02T10:02:00Z',
            },
            nextQuestion: null,
            nextExpectedFocusAreas: [],
            nextHints: [],
            currentQuestionNumber: 2,
            totalQuestions: 2,
            sessionCompleted: true,
            summaryReport: {
              averageScore: 88,
              questionsAnswered: 2,
              summaryMessage: 'Mock interview completed across 2 question(s) with average score 88/100.',
              technicalDepthScore: 88,
              clarityScore: 92,
              edgeCaseHandlingScore: 90,
              actionableImprovements: ['Mention write overhead'],
            },
          });
        }
        return jsonResponse({
          sessionId: 'int-1',
          evaluation: {
            id: 'ev-1',
            sessionId: 'int-1',
            topicId: null,
            topicTitle: null,
            evaluationType: 'MOCK_INTERVIEW_ANSWER',
            questionText: 'Question 1: Explain B-Tree indexing.',
            userAnswer: 'First detailed B-Tree answer.',
            overallScore: 86,
            rubricScores: { accuracy: 22, completeness: 21, clarity: 22, depth: 21 },
            strengths: ['Clear index explanation'],
            gaps: ['Mention write overhead'],
            idealAnswerOutline: 'Balanced leaf pages',
            followUpQuestion: 'Composite columns?',
            modelUsed: 'gemini-2.5-flash',
            createdAt: '2026-12-02T10:01:00Z',
          },
          nextQuestion: 'Question 2: Follow-up on composite index column order.',
          nextExpectedFocusAreas: ['Leftmost prefix'],
          nextHints: [],
          currentQuestionNumber: 2,
          totalQuestions: 2,
          sessionCompleted: false,
          summaryReport: null,
        });
      }
      return jsonResponse({ message: `Unhandled ${url}` }, 404);
    }) as typeof fetch;

    render(
      <MemoryRouter initialEntries={['/app/ai']}>
        <AppProviders>
          <AppRoutes />
        </AppProviders>
      </MemoryRouter>
    );

    await user.click(await screen.findByRole('tab', { name: /Mock Interview/i }));
    await user.click(screen.getByRole('button', { name: /^Start$/i }));

    expect(await screen.findByText('Question 1: Explain B-Tree indexing.')).toBeInTheDocument();
    await user.type(screen.getByLabelText(/Your Interview Answer/i), 'First detailed B-Tree answer with leaf pointers.');
    await user.click(screen.getByRole('button', { name: /Submit Answer/i }));

    expect(await screen.findByText('Question 2: Follow-up on composite index column order.')).toBeInTheDocument();
    expect(screen.getByTestId('interview-turn-history')).toHaveTextContent('Q1: Question 1: Explain B-Tree indexing.');

    await user.type(screen.getByLabelText(/Your Interview Answer/i), 'Composite index places equality before range columns.');
    await user.click(screen.getByRole('button', { name: /Submit Answer/i }));

    expect(await screen.findByTestId('interview-final-scorecard')).toBeInTheDocument();
    expect(submittedSecondTurnHasPreviousTurns).toBe(true);
    expect(screen.getByTestId('interview-final-scorecard')).toHaveTextContent('Technical Depth');
    expect(screen.getByTestId('interview-final-scorecard')).toHaveTextContent('Mention write overhead');
  });
});
