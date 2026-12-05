import { useRef, useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Database, FileUp, Trash2 } from 'lucide-react';
import { adminRagApi } from '@/features/admin/adminRagApi';
import { adminSyllabusApi } from '@/features/admin/adminSyllabusApi';
import { ApiClientError } from '@/lib/apiClient';
import { ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Select, Textarea } from '@/components/ui/form-controls';

export function AdminKnowledgePage() {
  const queryClient = useQueryClient();
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  const [title, setTitle] = useState('');
  const [sourceType, setSourceType] = useState<'MARKDOWN' | 'SYLLABUS'>('MARKDOWN');
  const [domainId, setDomainId] = useState('');
  const [topicId, setTopicId] = useState('');
  const [content, setContent] = useState('');

  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const docsQuery = useQuery({
    queryKey: ['admin', 'rag', 'documents'],
    queryFn: adminRagApi.listDocuments,
  });

  const domainsQuery = useQuery({
    queryKey: ['admin', 'domains'],
    queryFn: adminSyllabusApi.listDomains,
  });

  const topicsQuery = useQuery({
    queryKey: ['admin', 'topics'],
    queryFn: adminSyllabusApi.listTopics,
  });

  const refreshDocs = async () => {
    await queryClient.invalidateQueries({ queryKey: ['admin', 'rag', 'documents'] });
  };

  const ingestTextMutation = useMutation({
    mutationFn: () =>
      adminRagApi.ingestText({
        title: title.trim(),
        sourceType,
        content: content.trim(),
        domainId: domainId || undefined,
        topicId: topicId || undefined,
      }),
    onSuccess: async (doc) => {
      setErrorMsg(null);
      setFeedback(
        doc.duplicateSkipped
          ? `Skipped duplicate "${doc.title}" (matching SHA-256 checksum already indexed).`
          : `Indexed "${doc.title}" across ${doc.chunkCount} vector chunk(s).`
      );
      setTitle('');
      setContent('');
      await refreshDocs();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to ingest knowledge document');
    },
  });

  const uploadFileMutation = useMutation({
    mutationFn: (file: File) =>
      adminRagApi.uploadDocument({
        file,
        title: title.trim() || undefined,
        domainId: domainId || undefined,
        topicId: topicId || undefined,
      }),
    onSuccess: async (doc) => {
      setErrorMsg(null);
      setFeedback(
        doc.duplicateSkipped
          ? `Skipped duplicate file "${doc.title}" (SHA-256 already indexed).`
          : `Uploaded & indexed "${doc.title}" (${doc.chunkCount} chunk(s)).`
      );
      setTitle('');
      await refreshDocs();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to upload knowledge file');
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (documentId: string) => adminRagApi.deleteDocument(documentId),
    onSuccess: async () => {
      setErrorMsg(null);
      setFeedback('Knowledge document and vector chunks deleted.');
      await refreshDocs();
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to delete document');
    },
  });

  const handleTextSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!title.trim() || content.trim().length < 20) {
      setErrorMsg('Provide a title and at least 20 characters of study content.');
      return;
    }
    ingestTextMutation.mutate();
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
          <Database className="h-6 w-6 text-primary" />
          Knowledge Base &amp; RAG Index (pgvector)
        </h1>
        <p className="text-sm text-muted-foreground">
          Ingest curated PDFs, Markdown study guides, and syllabus notes into PostgreSQL pgvector (768-d HNSW).
        </p>
      </div>

      {feedback && <Alert variant="success">{feedback}</Alert>}
      {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

      <div className="grid gap-6 lg:grid-cols-2">
        {/* Ingest Document Panel */}
        <Card>
          <CardHeader>
            <CardTitle className="text-base">Ingest Study Material</CardTitle>
            <CardDescription className="text-xs">
              Duplicate SHA-256 documents are skipped idempotently without re-embedding.
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <form onSubmit={handleTextSubmit} className="space-y-3">
              <div className="grid gap-3 sm:grid-cols-2">
                <div className="space-y-1">
                  <Label htmlFor="rag-title">Document Title</Label>
                  <Input
                    id="rag-title"
                    placeholder="e.g., PostgreSQL Indexing Guide"
                    value={title}
                    onChange={(e) => setTitle(e.target.value)}
                  />
                </div>
                <div className="space-y-1">
                  <Label htmlFor="rag-source-type">Source Type</Label>
                  <Select
                    id="rag-source-type"
                    value={sourceType}
                    onChange={(e) => setSourceType(e.target.value as 'MARKDOWN' | 'SYLLABUS')}
                  >
                    <option value="MARKDOWN">Markdown Guide</option>
                    <option value="SYLLABUS">Syllabus Notes</option>
                  </Select>
                </div>
              </div>

              <div className="grid gap-3 sm:grid-cols-2">
                <div className="space-y-1">
                  <Label htmlFor="rag-domain">Domain Tag (Optional)</Label>
                  <Select id="rag-domain" value={domainId} onChange={(e) => setDomainId(e.target.value)}>
                    <option value="">All / General</option>
                    {(domainsQuery.data ?? []).map((d) => (
                      <option key={d.id} value={d.id}>
                        {d.name}
                      </option>
                    ))}
                  </Select>
                </div>
                <div className="space-y-1">
                  <Label htmlFor="rag-topic">Topic Tag (Optional)</Label>
                  <Select id="rag-topic" value={topicId} onChange={(e) => setTopicId(e.target.value)}>
                    <option value="">General Topic</option>
                    {(topicsQuery.data ?? []).map((t) => (
                      <option key={t.id} value={t.id}>
                        {t.title}
                      </option>
                    ))}
                  </Select>
                </div>
              </div>

              <div className="space-y-1">
                <Label htmlFor="rag-content">Markdown / Text Content</Label>
                <Textarea
                  id="rag-content"
                  rows={5}
                  placeholder="Paste structured markdown notes, examples, or concept summaries (min 20 chars)..."
                  value={content}
                  onChange={(e) => setContent(e.target.value)}
                />
              </div>

              <div className="flex flex-wrap gap-2">
                <Button type="submit" disabled={ingestTextMutation.isPending}>
                  {ingestTextMutation.isPending ? 'Chunking & Embedding...' : 'Index Text Content'}
                </Button>

                <input
                  ref={fileInputRef}
                  type="file"
                  accept=".pdf,.md,.markdown,.txt"
                  aria-label="Upload RAG PDF or Markdown file"
                  className="sr-only"
                  onChange={(e) => {
                    const f = e.target.files?.[0];
                    if (f) uploadFileMutation.mutate(f);
                    e.target.value = '';
                  }}
                />
                <Button
                  type="button"
                  variant="outline"
                  disabled={uploadFileMutation.isPending}
                  onClick={() => fileInputRef.current?.click()}
                >
                  <FileUp className="h-4 w-4" />
                  {uploadFileMutation.isPending ? 'Uploading...' : 'Upload PDF / .md File'}
                </Button>
              </div>
            </form>
          </CardContent>
        </Card>

        {/* Indexed Documents List */}
        <Card>
          <CardHeader>
            <CardTitle className="text-base">Indexed Knowledge Documents</CardTitle>
            <CardDescription className="text-xs">
              Active documents chunked and embedded in pgvector.
            </CardDescription>
          </CardHeader>
          <CardContent>
            {docsQuery.isLoading ? (
              <LoadingState message="Loading indexed documents..." />
            ) : docsQuery.isError ? (
              <ErrorState
                error={docsQuery.error}
                fallbackMessage="Could not load RAG documents."
                onRetry={() => docsQuery.refetch()}
              />
            ) : (docsQuery.data ?? []).length === 0 ? (
              <p className="text-xs text-muted-foreground">No knowledge documents indexed yet.</p>
            ) : (
              <div className="space-y-2.5">
                {docsQuery.data!.map((doc) => (
                  <div
                    key={doc.id}
                    className="flex flex-wrap items-center justify-between gap-2 rounded-md border p-3 text-xs"
                  >
                    <div className="min-w-0 flex-1 space-y-1">
                      <div className="flex flex-wrap items-center gap-1.5">
                        <span className="font-semibold text-foreground">{doc.title}</span>
                        <Badge variant="outline" className="text-[10px]">
                          {doc.sourceType}
                        </Badge>
                        <Badge variant={doc.status === 'INDEXED' ? 'success' : 'secondary'} className="text-[10px]">
                          {doc.status} &middot; {doc.chunkCount} chunks
                        </Badge>
                      </div>
                      <p className="truncate text-[11px] text-muted-foreground">
                        {doc.topicTitle || doc.domainName || 'Global'} &middot; SHA-256: {doc.sha256Checksum.slice(0, 12)}...
                      </p>
                    </div>
                    <Button
                      type="button"
                      size="sm"
                      variant="ghost"
                      aria-label={`Delete document ${doc.title}`}
                      onClick={() => deleteMutation.mutate(doc.id)}
                      disabled={deleteMutation.isPending}
                    >
                      <Trash2 className="h-4 w-4 text-destructive" />
                    </Button>
                  </div>
                ))}
              </div>
            )}
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
