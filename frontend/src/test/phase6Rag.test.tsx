import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { AppProviders } from '@/app/providers';
import { AppRoutes } from '@/app/router';
import { setAccessToken } from '@/lib/apiClient';
import type { KnowledgeDocumentDto } from '@/types/api';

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
  id: 'u-rag-s1',
  email: 'rag.student@example.com',
  fullName: 'Ananya Rao',
  roles: ['ROLE_STUDENT'],
  active: true,
  emailVerified: true,
  lastLoginAt: null,
  createdAt: '2026-12-01T00:00:00Z',
};

const adminUser = {
  id: 'u-rag-a1',
  email: 'rag.admin@example.com',
  fullName: 'RAG Admin',
  roles: ['ROLE_ADMIN'],
  active: true,
  emailVerified: true,
  lastLoginAt: null,
  createdAt: '2026-12-01T00:00:00Z',
};

describe('PlacementCopilot Phase 6 RAG Citations & Admin Knowledge Base', () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    setAccessToken(null);
    window.localStorage.clear();
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    vi.restoreAllMocks();
  });

  it('renders verified Study Assistant citation badges and expands chunk snippets', async () => {
    const user = userEvent.setup();
    const verifiedCitations = [
      {
        sourceId: 'SRC-1',
        documentId: 'doc-1',
        documentTitle: 'PostgreSQL B-Tree Indexing Guide',
        chunkIndex: 0,
        snippet: 'Balanced B-Tree leaf pages support O(log N) range scans and sorted scans.',
        similarity: 0.92,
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
      if (url.endsWith('/ai/quota')) {
        return jsonResponse([]);
      }
      if (url.includes('/ai/sessions?')) {
        return jsonResponse({
          content: [
            {
              id: 'sess-rag-1',
              sessionType: 'STUDY_ASSISTANT',
              domainId: null,
              domainName: null,
              topicId: null,
              topicTitle: 'SQL & Relational Databases',
              title: 'SQL Indexes',
              status: 'ACTIVE',
              createdAt: '2026-12-02T05:00:00Z',
              updatedAt: '2026-12-02T05:00:00Z',
            },
          ],
          page: 0,
          size: 15,
          totalElements: 1,
          totalPages: 1,
          last: true,
        });
      }
      if (url.endsWith('/ai/sessions/sess-rag-1')) {
        return jsonResponse({
          session: {
            id: 'sess-rag-1',
            sessionType: 'STUDY_ASSISTANT',
            domainId: null,
            domainName: null,
            topicId: null,
            topicTitle: 'SQL & Relational Databases',
            title: 'SQL Indexes',
            status: 'ACTIVE',
            createdAt: '2026-12-02T05:00:00Z',
            updatedAt: '2026-12-02T05:01:00Z',
          },
          messages: [
            {
              id: 'm1',
              role: 'USER',
              content: 'Explain B-Tree indexes',
              structuredPayloadJson: null,
              citations: [],
              verifiedCitations: [],
              sequenceNumber: 1,
              createdAt: '2026-12-02T05:00:10Z',
            },
            {
              id: 'm2',
              role: 'ASSISTANT',
              content: 'B-Tree indexes store keys in sorted balanced pages.',
              structuredPayloadJson: JSON.stringify({
                answer: 'B-Tree indexes store keys in sorted balanced pages.',
                keyConcepts: ['B-Tree'],
                followUpSuggestions: [],
                practicePrompt: 'Create a composite index',
              }),
              citations: ['SRC-1'],
              verifiedCitations,
              sequenceNumber: 2,
              createdAt: '2026-12-02T05:00:12Z',
            },
          ],
          evaluations: [],
        });
      }
      return jsonResponse({ message: 'Not mocked: ' + url + ' method=' + init?.method }, 404);
    });

    renderWithRouter(['/app/ai']);

    const citationBadge = await screen.findByRole('button', {
      name: /\[SRC-1\] PostgreSQL B-Tree Indexing Guide/i,
    });
    expect(citationBadge).toBeInTheDocument();

    await user.click(citationBadge);
    expect(
      await screen.findByText(/Balanced B-Tree leaf pages support O\(log N\) range scans/i)
    ).toBeInTheDocument();
  });

  it('allows ADMIN to ingest and list RAG knowledge documents on /admin/knowledge', async () => {
    const user = userEvent.setup();
    let docs: KnowledgeDocumentDto[] = [
      {
        id: 'doc-initial',
        title: 'OOP Reference Guide',
        sourceType: 'SYLLABUS',
        sha256Checksum: 'abcdef1234567890abcdef1234567890',
        domainId: null,
        domainName: 'Common Foundation',
        topicId: null,
        topicTitle: 'Programming Fundamentals & OOP',
        chunkCount: 2,
        status: 'INDEXED',
        duplicateSkipped: false,
        createdAt: '2026-12-02T05:00:00Z',
      },
    ];

    globalThis.fetch = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.endsWith('/auth/refresh')) {
        return jsonResponse({ accessToken: 'jwt-admin', tokenType: 'Bearer', expiresIn: 900, user: adminUser });
      }
      if (url.endsWith('/admin/domains')) {
        return jsonResponse([]);
      }
      if (url.endsWith('/admin/topics')) {
        return jsonResponse([]);
      }
      if (url.endsWith('/admin/rag/documents') && (!init?.method || init.method === 'GET')) {
        return jsonResponse(docs);
      }
      if (url.endsWith('/admin/rag/documents') && init?.method === 'POST') {
        const created: KnowledgeDocumentDto = {
          id: 'doc-new',
          title: 'CAP Theorem Summary',
          sourceType: 'MARKDOWN',
          sha256Checksum: '99887766554433221100',
          domainId: null,
          domainName: null,
          topicId: null,
          topicTitle: null,
          chunkCount: 1,
          status: 'INDEXED',
          duplicateSkipped: false,
          createdAt: '2026-12-02T05:05:00Z',
        };
        docs = [created, ...docs];
        return jsonResponse(created, 201);
      }
      return jsonResponse({ message: 'Not mocked: ' + url }, 404);
    });

    renderWithRouter(['/admin/knowledge']);

    expect(await screen.findByText('OOP Reference Guide')).toBeInTheDocument();

    await user.type(screen.getByLabelText(/Document Title/i), 'CAP Theorem Summary');
    await user.type(
      screen.getByLabelText(/Markdown \/ Text Content/i),
      'Consistency, Availability, and Partition Tolerance define distributed database trade-offs.'
    );
    await user.click(screen.getByRole('button', { name: /Index Text Content/i }));

    expect(await screen.findByText(/Indexed "CAP Theorem Summary" across 1 vector chunk/i)).toBeInTheDocument();
    expect(screen.getByText('CAP Theorem Summary')).toBeInTheDocument();
  });
});
