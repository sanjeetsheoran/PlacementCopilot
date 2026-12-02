import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Archive, CheckCircle2, ExternalLink, Save, Search } from 'lucide-react';
import { domainsApi } from '@/features/domains/domainsApi';
import { roadmapApi } from '@/features/roadmap/roadmapApi';
import { ApiClientError } from '@/lib/apiClient';
import { EmptyState, ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Select, Textarea } from '@/components/ui/form-controls';
import { Input } from '@/components/ui/input';
import type { CompletedVaultTopicDto } from '@/types/api';

export function CompletedVaultPage() {
  const queryClient = useQueryClient();
  const [domainFilter, setDomainFilter] = useState<string>('');
  const [search, setSearch] = useState<string>('');
  const [page, setPage] = useState(0);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const myDomainsQuery = useQuery({
    queryKey: ['domains', 'me'],
    queryFn: domainsApi.getMyDomains,
  });

  const vaultQuery = useQuery({
    queryKey: ['roadmap', 'vault', domainFilter, search, page],
    queryFn: () =>
      roadmapApi.getCompletedVault({
        domainId: domainFilter || undefined,
        search: search || undefined,
        page,
        size: 10,
      }),
  });

  const saveNotesMutation = useMutation({
    mutationFn: ({ topicId, notes }: { topicId: string; notes: string }) =>
      roadmapApi.updateTopicNotes(topicId, notes),
    onSuccess: async () => {
      setErrorMessage(null);
      setStatusMessage('Vault revision notes updated.');
      await queryClient.invalidateQueries({ queryKey: ['roadmap', 'vault'] });
    },
    onError: (err) => {
      setStatusMessage(null);
      setErrorMessage(err instanceof ApiClientError ? err.message : 'Failed to update notes.');
    },
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
            <Archive className="h-6 w-6 text-primary" />
            Completed Vault
          </h1>
          <p className="text-sm text-muted-foreground">
            Deduplicated archive of mastered canonical topics, revision notes, and resources.
          </p>
        </div>
        <Button asChild variant="outline">
          <Link to="/app/roadmap">Back to My Roadmaps</Link>
        </Button>
      </div>

      {statusMessage && <Alert variant="success">{statusMessage}</Alert>}
      {errorMessage && <Alert variant="destructive">{errorMessage}</Alert>}

      {/* Filter Bar */}
      <Card>
        <CardContent className="grid gap-3 pt-5 sm:grid-cols-3">
          <div className="relative sm:col-span-2">
            <Search className="pointer-events-none absolute left-3 top-3 h-4 w-4 text-muted-foreground" />
            <Input
              className="pl-9"
              placeholder="Search completed topics or revision notes..."
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
              aria-label="Search Completed Vault"
            />
          </div>
          <Select
            value={domainFilter}
            onChange={(e) => {
              setDomainFilter(e.target.value);
              setPage(0);
            }}
            aria-label="Filter by Track"
          >
            <option value="">All Enrolled Tracks</option>
            {(myDomainsQuery.data ?? []).map((d) => (
              <option key={d.domainId} value={d.domainId}>
                {d.name}
              </option>
            ))}
          </Select>
        </CardContent>
      </Card>

      {vaultQuery.isLoading && <LoadingState message="Loading Completed Vault..." />}

      {vaultQuery.isError && (
        <ErrorState
          error={vaultQuery.error}
          fallbackMessage="Could not load Completed Vault."
          onRetry={() => vaultQuery.refetch()}
        />
      )}

      {vaultQuery.data && vaultQuery.data.content.length === 0 && (
        <EmptyState
          title="Your Completed Vault is empty"
          description="Complete subtopics or main topics in your roadmap to archive mastered modules here for fast interview revision."
          action={
            <Button asChild>
              <Link to="/app/roadmap">Explore My Roadmaps</Link>
            </Button>
          }
        />
      )}

      {vaultQuery.data && vaultQuery.data.content.length > 0 && (
        <div className="space-y-4">
          {vaultQuery.data.content.map((topic) => (
            <VaultTopicCard
              key={topic.topicId}
              topic={topic}
              onSaveNotes={(notes) =>
                saveNotesMutation.mutate({ topicId: topic.topicId, notes })
              }
              saving={saveNotesMutation.isPending}
            />
          ))}

          {vaultQuery.data.totalPages > 1 && (
            <div className="flex items-center justify-between pt-2 text-sm">
              <span className="text-muted-foreground">
                Page {vaultQuery.data.page + 1} of {vaultQuery.data.totalPages} ({vaultQuery.data.totalElements} topics)
              </span>
              <div className="flex gap-2">
                <Button
                  type="button"
                  size="sm"
                  variant="outline"
                  disabled={page === 0}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                >
                  Previous
                </Button>
                <Button
                  type="button"
                  size="sm"
                  variant="outline"
                  disabled={vaultQuery.data.last}
                  onClick={() => setPage((p) => p + 1)}
                >
                  Next
                </Button>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}

function VaultTopicCard({
  topic,
  onSaveNotes,
  saving,
}: {
  topic: CompletedVaultTopicDto;
  onSaveNotes: (notes: string) => void;
  saving: boolean;
}) {
  const [notes, setNotes] = useState(topic.notes ?? '');

  return (
    <Card>
      <CardHeader className="pb-3">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div className="space-y-1">
            <div className="flex flex-wrap items-center gap-2">
              <Badge variant="success" className="gap-1">
                <CheckCircle2 className="h-3 w-3" />
                Mastered
              </Badge>
              <Badge variant="outline">{topic.difficulty}</Badge>
              {topic.completionSource && (
                <span className="text-xs text-muted-foreground">
                  Source: {topic.completionSource}
                </span>
              )}
              {topic.completedAt && (
                <span className="text-xs text-muted-foreground">
                  · Completed {new Date(topic.completedAt).toLocaleDateString()}
                </span>
              )}
            </div>
            <CardTitle className="text-lg">
              <Link to={`/app/roadmap/topics/${topic.topicId}`} className="hover:text-primary">
                {topic.title}
              </Link>
            </CardTitle>
            {topic.description && <CardDescription>{topic.description}</CardDescription>}
          </div>
          <div className="flex flex-wrap gap-1.5">
            {topic.domains.map((d) => (
              <Badge key={d.domainId} variant={d.mandatory ? 'default' : 'secondary'}>
                {d.name}
              </Badge>
            ))}
          </div>
        </div>
      </CardHeader>
      <CardContent className="space-y-4">
        <div className="flex flex-wrap gap-1.5">
          {topic.subtopics.map((s) => (
            <Badge key={s.id} variant="outline" className="font-normal">
              ✓ {s.title}
            </Badge>
          ))}
        </div>

        {topic.resources.length > 0 && (
          <div className="flex flex-wrap gap-2">
            {topic.resources.map((r) => (
              <a
                key={r.id}
                href={r.url}
                target="_blank"
                rel="noreferrer"
                className="inline-flex items-center gap-1 rounded border px-2 py-1 text-xs hover:border-primary hover:text-primary"
              >
                <span>{r.title}</span>
                <ExternalLink className="h-3 w-3" />
              </a>
            ))}
          </div>
        )}

        <div className="space-y-2 border-t pt-3">
          <label className="text-xs font-medium text-muted-foreground">Revision Notes</label>
          <Textarea
            rows={3}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Add revision notes for this completed topic..."
          />
          <Button
            type="button"
            size="sm"
            variant="outline"
            disabled={saving}
            onClick={() => onSaveNotes(notes)}
          >
            <Save className="h-3.5 w-3.5" />
            Save Notes
          </Button>
        </div>
      </CardContent>
    </Card>
  );
}
