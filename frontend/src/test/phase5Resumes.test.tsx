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
  id: 'u-res-1',
  email: 'resume.student@example.com',
  fullName: 'Rohan Sharma',
  roles: ['ROLE_STUDENT'],
  active: true,
  emailVerified: true,
  lastLoginAt: null,
  createdAt: '2026-12-01T00:00:00Z',
};

describe('PlacementCopilot Phase 5 Resume Storage, ATS & JD Matcher Flows', () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    setAccessToken(null);
    window.localStorage.clear();
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    vi.restoreAllMocks();
  });

  it('uploads PDF resume, sets primary, runs ATS analyzer, and matches JD with clickable syllabus links', async () => {
    const user = userEvent.setup();
    let resumes = [
      {
        id: 'res-1',
        originalFilename: 'rohan_cv.pdf',
        contentType: 'application/pdf',
        fileSizeBytes: 24576,
        primary: true,
        textLength: 420,
        createdAt: '2026-12-01T10:00:00Z',
        updatedAt: '2026-12-01T10:00:00Z',
      },
    ];
    let atsAnalyses: unknown[] = [];
    let jdMatches: unknown[] = [];

    globalThis.fetch = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) {
        return jsonResponse({ accessToken: 'jwt-res', tokenType: 'Bearer', expiresIn: 900, user: studentUser });
      }
      if (url.endsWith('/resumes') && (!init?.method || init.method === 'GET')) {
        return jsonResponse(resumes);
      }
      if (url.endsWith('/resumes') && init?.method === 'POST') {
        const created = {
          id: 'res-2',
          originalFilename: 'rohan_backend.pdf',
          contentType: 'application/pdf',
          fileSizeBytes: 30720,
          primary: false,
          textLength: 550,
          createdAt: '2026-12-02T10:00:00Z',
          updatedAt: '2026-12-02T10:00:00Z',
        };
        resumes = [resumes[0], created];
        return jsonResponse(created, 201);
      }
      if (url.endsWith('/resumes/res-2/primary') && init?.method === 'PATCH') {
        resumes = resumes.map((r) => ({ ...r, primary: r.id === 'res-2' }));
        return jsonResponse(resumes.find((r) => r.id === 'res-2'));
      }
      if (url.match(/\/resumes\/res-(1|2)$/) && (!init?.method || init.method === 'GET')) {
        const id = url.endsWith('res-2') ? 'res-2' : 'res-1';
        return jsonResponse({
          summary: resumes.find((r) => r.id === id),
          extractedTextPreview: 'Rohan Sharma | Java, Spring Boot, PostgreSQL, Docker',
          atsAnalyses,
          jdMatches,
        });
      }
      if (url.match(/\/resumes\/res-(1|2)\/analyze$/) && init?.method === 'POST') {
        const report = {
          id: 'ats-1',
          resumeId: url.includes('res-2') ? 'res-2' : 'res-1',
          targetRole: 'Java Backend Engineer',
          atsScore: 85,
          overallScore: 87,
          strengths: ['Strong Java backend & relational DB projects'],
          weaknesses: ['Include API latency or scale benchmarks'],
          missingSections: [],
          bulletImprovements: [
            {
              original: 'Built backend endpoints',
              improved: 'Engineered Spring Boot endpoints supporting 5k req/min under 50ms p95',
              reason: 'Quantifies impact',
            },
          ],
          recommendedKeywords: ['Spring Security', 'Flyway'],
          sectionFeedback: [
            { section: 'Experience & Projects', score: 86, feedback: 'Solid technical architecture detail' },
          ],
          modelUsed: 'gemini-2.5-pro',
          createdAt: '2026-12-02T10:01:00Z',
        };
        atsAnalyses = [report];
        return jsonResponse(report, 201);
      }
      if (url.match(/\/resumes\/res-(1|2)\/match-jd$/) && init?.method === 'POST') {
        const match = {
          id: 'jd-1',
          resumeId: url.includes('res-2') ? 'res-2' : 'res-1',
          targetRole: 'Backend Software Engineer',
          companyName: 'Acme Tech',
          matchPercentage: 78,
          overallScore: 80,
          matchedSkills: ['Java', 'Spring Boot'],
          missingSkills: ['SQL Indexing', 'Kafka'],
          tailoredBullets: [
            { targetSection: 'Projects', suggestion: 'Detail PostgreSQL B-tree indexing gains' },
          ],
          recommendedTopics: [
            {
              topicId: '30000000-0000-0000-0000-000000000004',
              slug: 'sql-relational-databases',
              title: 'SQL & Relational Databases',
              domainName: 'Common Foundation',
            },
          ],
          actionPlan: ['Complete SQL query tuning subtopics'],
          modelUsed: 'gemini-2.5-pro',
          createdAt: '2026-12-02T10:02:00Z',
        };
        jdMatches = [match];
        return jsonResponse(match, 201);
      }
      return jsonResponse({ message: 'Not mocked: ' + url }, 404);
    });

    renderWithRouter(['/app/resumes']);

    expect(await screen.findByText(/Resume Analyzer & JD Matcher/i)).toBeInTheDocument();
    expect(await screen.findByText('rohan_cv.pdf')).toBeInTheDocument();

    // 1. Upload second PDF resume
    const fileInput = screen.getByLabelText(/Upload resume file/i) as HTMLInputElement;
    const pdfFile = new File(['%PDF-1.4 sample'], 'rohan_backend.pdf', { type: 'application/pdf' });
    await user.upload(fileInput, pdfFile);
    expect(await screen.findByText('rohan_backend.pdf')).toBeInTheDocument();

    // 2. Run ATS Analysis
    await user.type(screen.getByLabelText(/ATS Target Role/i), 'Java Backend Engineer');
    await user.click(screen.getByRole('button', { name: /Run ATS Analysis/i }));
    expect(await screen.findByText('85 / 100')).toBeInTheDocument();
    expect(screen.getByText(/Strong Java backend & relational DB projects/i)).toBeInTheDocument();

    // 3. Switch to JD Matcher & match JD with clickable syllabus topic link
    await user.click(screen.getByRole('tab', { name: /Resume-JD Matcher/i }));
    await user.type(
      screen.getByLabelText(/Job Description/i),
      'Seeking a Java Backend Engineer experienced with Spring Boot, SQL Indexing, PostgreSQL query tuning, and distributed Kafka pipelines.'
    );
    await user.click(screen.getByRole('button', { name: /Match Job Description/i }));

    expect(await screen.findByText('78% Match')).toBeInTheDocument();
    const topicLink = screen.getByRole('link', { name: /SQL & Relational Databases/i });
    expect(topicLink).toHaveAttribute('href', '/app/roadmap/topics/30000000-0000-0000-0000-000000000004');
  });
});
