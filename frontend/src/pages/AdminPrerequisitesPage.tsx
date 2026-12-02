import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowRight, GitBranch, Plus, Trash2 } from 'lucide-react';
import { adminSyllabusApi } from '@/features/admin/adminSyllabusApi';
import { ApiClientError } from '@/lib/apiClient';
import { EmptyState, ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Select } from '@/components/ui/form-controls';
import { Label } from '@/components/ui/label';

export function AdminPrerequisitesPage() {
  const queryClient = useQueryClient();
  const [topicId, setTopicId] = useState('');
  const [prerequisiteTopicId, setPrerequisiteTopicId] = useState('');
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const topicsQuery = useQuery({
    queryKey: ['admin', 'topics'],
    queryFn: adminSyllabusApi.listTopics,
  });

  const edgesQuery = useQuery({
    queryKey: ['admin', 'prerequisites'],
    queryFn: adminSyllabusApi.listPrerequisites,
  });

  const invalidate = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['admin', 'prerequisites'] }),
      queryClient.invalidateQueries({ queryKey: ['admin', 'topics'] }),
      queryClient.invalidateQueries({ queryKey: ['roadmap'] }),
    ]);
  };

  const createMutation = useMutation({
    mutationFn: adminSyllabusApi.createPrerequisite,
    onSuccess: async (edge) => {
      setErrorMsg(null);
      setFeedback(
        `Added prerequisite: "${edge.topicTitle}" now requires "${edge.prerequisiteTopicTitle}".`
      );
      await invalidate();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(
        err instanceof ApiClientError ? `${err.errorCode}: ${err.message}` : 'Failed to create prerequisite.'
      );
    },
  });

  const deleteMutation = useMutation({
    mutationFn: adminSyllabusApi.deletePrerequisite,
    onSuccess: async () => {
      setErrorMsg(null);
      setFeedback('Prerequisite edge removed.');
      await invalidate();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to remove prerequisite.');
    },
  });

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!topicId || !prerequisiteTopicId) return;
    createMutation.mutate({ topicId, prerequisiteTopicId });
  };

  const activeTopics = (topicsQuery.data ?? []).filter((t) => t.active);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
          <GitBranch className="h-6 w-6 text-primary" />
          Prerequisite DAG Manager
        </h1>
        <p className="text-sm text-muted-foreground">
          Configure main-topic dependencies. Circular dependencies are automatically detected and rejected.
        </p>
      </div>

      {feedback && <Alert variant="success">{feedback}</Alert>}
      {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

      <Card>
        <CardHeader>
          <CardTitle className="text-base">Add Prerequisite Edge</CardTitle>
          <CardDescription>
            Target topic remains locked until its prerequisite topic is completed.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSubmit} className="grid gap-4 sm:grid-cols-3 sm:items-end">
            <div className="space-y-1.5">
              <Label htmlFor="target-topic">Target Topic (Locked Until Ready)</Label>
              <Select
                id="target-topic"
                value={topicId}
                onChange={(e) => setTopicId(e.target.value)}
                required
              >
                <option value="">Select target topic...</option>
                {activeTopics.map((t) => (
                  <option key={t.id} value={t.id}>
                    {t.title}
                  </option>
                ))}
              </Select>
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="prereq-topic">Requires Prerequisite Topic</Label>
              <Select
                id="prereq-topic"
                value={prerequisiteTopicId}
                onChange={(e) => setPrerequisiteTopicId(e.target.value)}
                required
              >
                <option value="">Select prerequisite...</option>
                {activeTopics.map((t) => (
                  <option key={t.id} value={t.id}>
                    {t.title}
                  </option>
                ))}
              </Select>
            </div>

            <Button type="submit" disabled={createMutation.isPending}>
              <Plus className="h-4 w-4" />
              Add Dependency
            </Button>
          </form>
        </CardContent>
      </Card>

      {edgesQuery.isLoading && <LoadingState message="Loading prerequisite DAG..." />}
      {edgesQuery.isError && <ErrorState error={edgesQuery.error} onRetry={() => edgesQuery.refetch()} />}

      {edgesQuery.data && edgesQuery.data.length === 0 && (
        <EmptyState
          title="No prerequisite edges configured"
          description="All topics are currently unlocked immediately."
        />
      )}

      {edgesQuery.data && edgesQuery.data.length > 0 && (
        <Card>
          <CardHeader>
            <CardTitle className="text-base">Active Prerequisite Edges ({edgesQuery.data.length})</CardTitle>
          </CardHeader>
          <CardContent className="divide-y">
            {edgesQuery.data.map((edge) => (
              <div key={edge.id} className="flex flex-wrap items-center justify-between gap-3 py-3 text-sm">
                <div className="flex flex-wrap items-center gap-2">
                  <Badge variant="outline">{edge.topicTitle}</Badge>
                  <span className="flex items-center gap-1 text-xs text-muted-foreground">
                    requires <ArrowRight className="h-3.5 w-3.5" />
                  </span>
                  <Badge variant="secondary">{edge.prerequisiteTopicTitle}</Badge>
                </div>
                <Button
                  type="button"
                  size="sm"
                  variant="ghost"
                  className="text-destructive hover:text-destructive"
                  disabled={deleteMutation.isPending}
                  onClick={() => deleteMutation.mutate(edge.id)}
                >
                  <Trash2 className="h-3.5 w-3.5" />
                  Remove
                </Button>
              </div>
            ))}
          </CardContent>
        </Card>
      )}
    </div>
  );
}
