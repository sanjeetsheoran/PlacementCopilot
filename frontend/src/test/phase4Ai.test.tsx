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
  id: 'u-ai-1',
  email: 'ai.student@example.com',
  fullName: 'Arjun Nair',
  roles: ['ROLE_STUDENT'],
  active: true,
  emailVerified: true,
  lastLoginAt: null,
  createdAt: '2026-12-01T00:00:00Z',
};

const sampleDomainId = '20000000-0000-0000-0000-000000000001';
const sampleTopicId = '30000000-0000-0000-0000-000000000001';

describe('PlacementCopilot Phase 4 AI Hub Flows', () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    setAccessToken(null);
    window.localStorage.clear();
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    vi.restoreAllMocks();
  });

  it('supports Study Assistant chat, Mock Interview evaluation, Practice Question Generator, and AI Mentor briefing', async () => {
    const user = userEvent.setup();
    let chatMessages: Array<{
      id: string;
      role: 'USER' | 'ASSISTANT';
      content: string;
      structuredPayloadJson: string | null;
      citations: string[];
      sequenceNumber: number;
      createdAt: string;
    }> = [];

    globalThis.fetch = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) {
        return jsonResponse({ accessToken: 'jwt-ai', tokenType: 'Bearer', expiresIn: 900, user: studentUser });
      }
      if (url.endsWith('/domains/me')) {
        return jsonResponse([
          {
            enrollmentId: 'e-1',
            domainId: sampleDomainId,
            slug: 'common-foundation',
            name: 'Common Foundation',
            description: 'Core CS',
            mandatory: true,
            priorityWeight: 1.0,
            enrolledAt: '2026-12-01T00:00:00Z',
          },
        ]);
      }
      if (url.includes(`/domains/${sampleDomainId}/syllabus`)) {
        return jsonResponse({
          domain: {
            id: sampleDomainId,
            slug: 'common-foundation',
            name: 'Common Foundation',
            description: 'Core CS',
            mandatory: true,
            defaultReadinessWeight: 1.0,
            displayOrder: 1,
            topicCount: 1,
            totalWeight: 12,
          },
          syllabusVersionId: 'v-1',
          versionCode: 'v1.0.0',
          versionTitle: 'Core 2026',
          topics: [
            {
              id: sampleTopicId,
              slug: 'programming-fundamentals-oop',
              title: 'Programming Fundamentals & OOP',
              description: 'OOP basics',
              weight: 12,
              estimatedHours: 10,
              difficulty: 'BEGINNER',
              displayOrder: 1,
              core: true,
              prerequisiteTopicIds: [],
              subtopics: [],
              resources: [],
            },
          ],
        });
      }
      if (url.endsWith('/ai/quota')) {
        return jsonResponse([
          { featureKey: 'STUDY_ASSISTANT', modelName: 'gemini-2.5-flash', enabled: true, dailyLimit: 50, usedToday: 1, remainingToday: 49 },
        ]);
      }
      if (url.includes('/ai/sessions?')) {
        return jsonResponse({ content: [], page: 0, size: 15, totalElements: 0, totalPages: 0, last: true });
      }
      if (url.endsWith('/ai/study-assistant/sessions') && init?.method === 'POST') {
        return jsonResponse(
          {
            id: 'ai-sess-1',
            sessionType: 'STUDY_ASSISTANT',
            domainId: sampleDomainId,
            domainName: 'Common Foundation',
            topicId: sampleTopicId,
            topicTitle: 'Programming Fundamentals & OOP',
            title: 'Study: Programming Fundamentals & OOP',
            status: 'ACTIVE',
            createdAt: '2026-12-02T05:00:00Z',
            updatedAt: '2026-12-02T05:00:00Z',
          },
          201
        );
      }
      if (url.endsWith('/ai/study-assistant/sessions/ai-sess-1/messages') && init?.method === 'POST') {
        chatMessages = [
          {
            id: 'msg-1',
            role: 'USER',
            content: 'Explain polymorphism in Java',
            structuredPayloadJson: null,
            citations: [],
            sequenceNumber: 1,
            createdAt: '2026-12-02T05:01:00Z',
          },
          {
            id: 'msg-2',
            role: 'ASSISTANT',
            content: 'Polymorphism allows a base reference to invoke overridden subclass methods dynamically.',
            structuredPayloadJson: JSON.stringify({
              answer: 'Polymorphism allows a base reference to invoke overridden subclass methods dynamically.',
              keyConcepts: ['Method Overriding', 'Dynamic Dispatch'],
              followUpSuggestions: ['Compare overloading vs overriding'],
              practicePrompt: 'Implement Shape.area() in Circle and Rectangle',
            }),
            citations: [],
            sequenceNumber: 2,
            createdAt: '2026-12-02T05:01:02Z',
          },
        ];
        return jsonResponse({
          sessionId: 'ai-sess-1',
          messageId: 'msg-2',
          answer: 'Polymorphism allows a base reference to invoke overridden subclass methods dynamically.',
          keyConcepts: ['Method Overriding', 'Dynamic Dispatch'],
          followUpSuggestions: ['Compare overloading vs overriding'],
          practicePrompt: 'Implement Shape.area() in Circle and Rectangle',
          citedSourceIds: [],
          createdAt: '2026-12-02T05:01:02Z',
        });
      }
      if (url.endsWith('/ai/sessions/ai-sess-1')) {
        return jsonResponse({
          session: {
            id: 'ai-sess-1',
            sessionType: 'STUDY_ASSISTANT',
            domainId: sampleDomainId,
            domainName: 'Common Foundation',
            topicId: sampleTopicId,
            topicTitle: 'Programming Fundamentals & OOP',
            title: 'Study: Programming Fundamentals & OOP',
            status: 'ACTIVE',
            createdAt: '2026-12-02T05:00:00Z',
            updatedAt: '2026-12-02T05:01:02Z',
          },
          messages: chatMessages,
          evaluations: [],
        });
      }
      if (url.includes('/ai/evaluations')) {
        return jsonResponse({ content: [], page: 0, size: 5, totalElements: 0, totalPages: 0, last: true });
      }
      if (url.endsWith('/ai/mock-interviews') && init?.method === 'POST') {
        return jsonResponse(
          {
            session: {
              id: 'mi-1',
              sessionType: 'MOCK_INTERVIEW',
              domainId: sampleDomainId,
              domainName: 'Common Foundation',
              topicId: sampleTopicId,
              topicTitle: 'Programming Fundamentals & OOP',
              title: 'Mock Interview: Programming Fundamentals & OOP',
              status: 'ACTIVE',
              createdAt: '2026-12-02T05:02:00Z',
              updatedAt: '2026-12-02T05:02:00Z',
            },
            difficulty: 'INTERMEDIATE',
            targetRole: 'Software Engineer',
            totalQuestions: 3,
            currentQuestionNumber: 1,
            question: 'How does JVM dynamic method dispatch work?',
            expectedFocusAreas: ['Virtual Method Table', 'Runtime Binding'],
            hintsAvailable: ['Compare static vs virtual calls'],
          },
          201
        );
      }
      if (url.endsWith('/ai/mock-interviews/mi-1/answer') && init?.method === 'POST') {
        return jsonResponse({
          sessionId: 'mi-1',
          evaluation: {
            id: 'eval-1',
            sessionId: 'mi-1',
            topicId: sampleTopicId,
            topicTitle: 'Programming Fundamentals & OOP',
            evaluationType: 'MOCK_INTERVIEW_ANSWER',
            questionText: 'How does JVM dynamic method dispatch work?',
            userAnswer: 'JVM checks actual heap object type via invokevirtual vtable.',
            overallScore: 86,
            rubricScores: { accuracy: 23, completeness: 21, clarity: 22, depth: 20 },
            strengths: ['Mentioned runtime heap type & invokevirtual'],
            gaps: ['Explain interface default method edge case'],
            idealAnswerOutline: 'Explain vtable lookup based on runtime class metadata.',
            followUpQuestion: 'What happens with final methods?',
            modelUsed: 'gemini-2.5-flash',
            createdAt: '2026-12-02T05:03:00Z',
          },
          nextQuestion: 'How do interfaces achieve multiple inheritance safely?',
          nextExpectedFocusAreas: ['Diamond problem', 'Default methods'],
          nextHints: ['Java 8 default conflict rules'],
          currentQuestionNumber: 2,
          totalQuestions: 3,
          sessionCompleted: false,
          summaryReport: null,
        });
      }
      if (url.endsWith('/ai/questions/generate') && init?.method === 'POST') {
        return jsonResponse({
          sessionId: 'qgen-1',
          topicId: sampleTopicId,
          topicTitle: 'Programming Fundamentals & OOP',
          difficulty: 'INTERMEDIATE',
          questions: [
            {
              id: 'q-1',
              type: 'MCQ',
              prompt: 'Which dispatch strategy selects overridden methods in Java?',
              options: ['Compile-time binding', 'Dynamic dispatch', 'Operator overloading', 'Macro expansion'],
              correctAnswer: 'Dynamic dispatch',
              explanation: 'Overridden instance methods resolve against the runtime object class.',
              hints: ['Happens during execution'],
            },
          ],
        });
      }
      if (url.endsWith('/ai/mentor/briefing') && init?.method === 'POST') {
        return jsonResponse({
          sessionId: 'mentor-1',
          summary: 'You are making steady progress in Common Foundation; keep your streak active.',
          priorityActions: [
            {
              title: 'Finish OOP Subtopics',
              reason: 'Unlocks DSA next in your study queue.',
              actionType: 'STUDY_TOPIC',
            },
          ],
          weakTopics: [
            { topicTitle: 'Programming Fundamentals & OOP', observation: 'Deepen runtime dispatch examples.' },
          ],
          streakAdvice: 'Study at least 30 minutes today to preserve momentum.',
          interviewReadinessTips: ['Narrate complexity trade-offs clearly'],
          generatedAt: '2026-12-02T05:05:00Z',
        });
      }
      return jsonResponse({ message: 'Not mocked: ' + url }, 404);
    });

    renderWithRouter(['/app/ai']);

    expect(await screen.findByText(/AI Career Coach & Practice Hub/i)).toBeInTheDocument();

    // 1. Study Assistant chat
    await user.type(screen.getByLabelText(/Study Assistant question/i), 'Explain polymorphism in Java');
    await user.click(screen.getByRole('button', { name: /^Ask$/i }));

    expect(await screen.findByText(/base reference to invoke overridden subclass methods/i)).toBeInTheDocument();
    expect(screen.getByText('Method Overriding')).toBeInTheDocument();
    expect(screen.getByText(/Implement Shape\.area\(\)/i)).toBeInTheDocument();

    // 2. Mock Interview & Answer Evaluation
    await user.click(screen.getByRole('tab', { name: /Mock Interview/i }));
    expect(await screen.findByText(/Start Adaptive Mock Interview/i)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /^Start$/i }));

    expect(await screen.findByText(/How does JVM dynamic method dispatch work\?/i)).toBeInTheDocument();
    await user.type(
      screen.getByLabelText(/Your Interview Answer/i),
      'JVM checks actual heap object type via invokevirtual vtable.'
    );
    await user.click(screen.getByRole('button', { name: /Submit Answer/i }));

    expect(await screen.findByText('86 / 100')).toBeInTheDocument();
    expect(screen.getByText(/How do interfaces achieve multiple inheritance safely\?/i)).toBeInTheDocument();

    // 3. Practice Question Generator
    await user.click(screen.getByRole('tab', { name: /Practice Generator/i }));
    await user.click(screen.getByRole('button', { name: /Generate/i }));

    expect(await screen.findByText(/Which dispatch strategy selects overridden methods in Java\?/i)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Dynamic dispatch' }));
    await user.click(screen.getByRole('button', { name: /Reveal Answer & Explanation/i }));
    expect(await screen.findByText(/Answer: Dynamic dispatch/i)).toBeInTheDocument();

    // 4. Personalized AI Mentor
    await user.click(screen.getByRole('tab', { name: /AI Mentor/i }));
    await user.click(screen.getByRole('button', { name: /Generate Mentor Briefing/i }));

    expect(await screen.findByText(/You are making steady progress in Common Foundation/i)).toBeInTheDocument();
    expect(screen.getByText('Finish OOP Subtopics')).toBeInTheDocument();
    expect(screen.getByText(/Study at least 30 minutes today/i)).toBeInTheDocument();
  });
});
