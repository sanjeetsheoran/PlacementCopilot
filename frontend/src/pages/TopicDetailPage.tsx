import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowLeft,
  CheckCircle2,
  ExternalLink,
  Flame,
  Lock,
  Save,
} from 'lucide-react';
import { roadmapApi } from '@/features/roadmap/roadmapApi';
import { ApiClientError } from '@/lib/apiClient';
import { ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { ProgressBar } from '@/components/shared/ProgressBar';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Textarea } from '@/components/ui/form-controls';
import { cn } from '@/lib/utils';

export function TopicDetailPage() {
  const { topicId } = useParams<{ topicId: string }>();
  const queryClient = useQueryClient();

  const [notesDraft, setNotesDraft] = useState('');
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const topicQuery = useQuery({
    queryKey: ['roadmap', 'topic', topicId],
    queryFn: () => roadmapApi.getTopicDetail(topicId!),
    enabled: Boolean(topicId),
  });

  useEffect(() => {
    if (topicQuery.data) {
      setNotesDraft(topicQuery.data.notes ?? '');
    }
  }, [topicQuery.data]);

  const invalidateAll = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['roadmap'] }),
      queryClient.invalidateQueries({ queryKey: ['progress', 'readiness'] }),
      queryClient.invalidateQueries({ queryKey: ['domains', 'me'] }),
    ]);
  };

  const toggleSubtopicMutation = useMutation({
    mutationFn: ({ subtopicId, completed }: { subtopicId: string; completed: boolean }) =>
      roadmapApi.toggleSubtopic(subtopicId, completed),
    onSuccess: async () => {
      setErrorMsg(null);
      await invalidateAll();
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to update subtopic.');
    },
  });

  const toggleTopicMutation = useMutation({
    mutationFn: ({ completed }: { completed: boolean }) =>
      roadmapApi.toggleTopic(topicId!, completed),
    onSuccess: async (res) => {
      setErrorMsg(null);
      setFeedback(
        res.status === 'COMPLETED'
          ? 'Main topic and all its subtopics marked complete.'
          : 'Main topic reopened.'
      );
      await invalidateAll();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to update main topic.');
    },
  });

  const saveNotesMutation = useMutation({
    mutationFn: () => roadmapApi.updateTopicNotes(topicId!, notesDraft),
    onSuccess: async () => {
      setErrorMsg(null);
      setFeedback('Revision notes saved.');
      await invalidateAll();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to save revision notes.');
    },
  });

  if (topicQuery.isLoading) {
    return <LoadingState message="Loading canonical topic details..." />;
  }

  if (topicQuery.isError || !topicQuery.data) {
    return (
      <ErrorState
        error={topicQuery.error}
        fallbackMessage="Could not load topic details."
        onRetry={() => topicQuery.refetch()}
      />
    );
  }

  const topic = topicQuery.data;
  const isLocked = topic.eligibilityStatus === 'LOCKED';
  const isCompleted = topic.eligibilityStatus === 'COMPLETED';
  const subtopicPercent =
    topic.totalSubtopics > 0 ? (topic.completedSubtopics / topic.totalSubtopics) * 100 : 0;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <Button asChild variant="ghost" size="sm">
          <Link to="/app/roadmap">
            <ArrowLeft className="h-4 w-4" />
            Back to My Roadmaps
          </Link>
        </Button>

        {!isLocked && (
          <Button
            type="button"
            variant={isCompleted ? 'outline' : 'default'}
            disabled={toggleTopicMutation.isPending}
            onClick={() => toggleTopicMutation.mutate({ completed: !isCompleted })}
          >
            {isCompleted ? 'Reopen Main Topic' : 'Mark Main Topic Complete'}
          </Button>
        )}
      </div>

      {feedback && <Alert variant="success">{feedback}</Alert>}
      {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

      {/* Header Card */}
      <Card className={cn(isLocked && 'border-muted-foreground/30 bg-muted/30')}>
        <CardHeader className="space-y-3">
          <div className="flex flex-wrap items-center gap-2">
            {topic.currentFocus && (
              <Badge variant="default" className="gap-1">
                <Flame className="h-3 w-3" />
                Current Focus
              </Badge>
            )}
            {isCompleted && (
              <Badge variant="success" className="gap-1">
                <CheckCircle2 className="h-3 w-3" />
                Completed ({topic.completionSource || 'COMPLETED'})
              </Badge>
            )}
            {isLocked && (
              <Badge variant="secondary" className="gap-1">
                <Lock className="h-3 w-3" />
                Locked
              </Badge>
            )}
            {!isLocked && !isCompleted && (
              <Badge variant={topic.progressStatus === 'IN_PROGRESS' ? 'warning' : 'outline'}>
                {topic.progressStatus === 'IN_PROGRESS' ? 'In Progress' : 'Available'}
              </Badge>
            )}
            <Badge variant="outline">{topic.difficulty}</Badge>
            <span className="font-mono text-xs text-muted-foreground">
              Weight {topic.weight} · {topic.estimatedHours}h estimated
            </span>
          </div>

          <div>
            <CardTitle className="text-2xl">{topic.title}</CardTitle>
            {topic.description && <CardDescription className="mt-1">{topic.description}</CardDescription>}
          </div>

          <div className="flex flex-wrap items-center gap-1.5">
            <span className="text-xs text-muted-foreground">Enrolled tracks sharing this topic:</span>
            {topic.enrolledDomainsContainingTopic.map((d) => (
              <Link key={d.domainId} to={`/app/roadmap/tracks/${d.domainId}`}>
                <Badge variant={d.mandatory ? 'default' : 'secondary'}>{d.name}</Badge>
              </Link>
            ))}
          </div>
        </CardHeader>
        <CardContent className="space-y-2 pt-0">
          <div className="flex items-center justify-between text-xs">
            <span className="text-muted-foreground">
              Subtopic Completion ({topic.completedSubtopics} / {topic.totalSubtopics})
            </span>
            <span className="font-mono font-medium">{subtopicPercent.toFixed(0)}%</span>
          </div>
          <ProgressBar value={subtopicPercent} label="Topic subtopic completion" />
        </CardContent>
      </Card>

      {/* Locked Explanation & Prerequisites */}
      {isLocked && (
        <Card className="border-amber-500/40 bg-amber-500/5">
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-base">
              <Lock className="h-4 w-4 text-amber-600 dark:text-amber-400" />
              Why This Topic Is Locked
            </CardTitle>
            <CardDescription>
              {topic.lockExplanation ||
                'Complete all mandatory prerequisite topics before starting this module.'}
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-2">
            <p className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
              Pending Prerequisites ({topic.blockingPrerequisites.length})
            </p>
            <div className="grid gap-2 sm:grid-cols-2">
              {topic.blockingPrerequisites.map((pre) => (
                <Link
                  key={pre.topicId}
                  to={`/app/roadmap/topics/${pre.topicId}`}
                  className="flex items-center justify-between rounded-md border bg-background p-3 text-sm hover:border-primary"
                >
                  <span className="font-medium">{pre.title}</span>
                  <Badge variant="warning">Pending</Badge>
                </Link>
              ))}
            </div>
          </CardContent>
        </Card>
      )}

      {/* Full Prerequisite List (when any exist) */}
      {topic.allPrerequisites.length > 0 && !isLocked && (
        <Card>
          <CardHeader className="pb-3">
            <CardTitle className="text-base">Prerequisites Satisfied</CardTitle>
          </CardHeader>
          <CardContent className="flex flex-wrap gap-2">
            {topic.allPrerequisites.map((pre) => (
              <Link key={pre.topicId} to={`/app/roadmap/topics/${pre.topicId}`}>
                <Badge variant="success" className="gap-1">
                  <CheckCircle2 className="h-3 w-3" />
                  {pre.title}
                </Badge>
              </Link>
            ))}
          </CardContent>
        </Card>
      )}

      {/* Subtopic Checklist */}
      <Card>
        <CardHeader>
          <CardTitle className="text-base">Subtopic Checklist (Level 2)</CardTitle>
          <CardDescription>
            Each subtopic contributes equal weight ({topic.totalSubtopics > 0 ? (topic.weight / topic.totalSubtopics).toFixed(2) : '0.00'} pts) toward this topic.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <div className="divide-y rounded-md border">
            {topic.subtopics.map((sub) => (
              <label
                key={sub.id}
                className={cn(
                  'flex items-start gap-3 p-3.5 text-sm',
                  isLocked ? 'cursor-not-allowed opacity-60' : 'cursor-pointer hover:bg-muted/40'
                )}
              >
                <input
                  type="checkbox"
                  className="mt-0.5 h-4 w-4 rounded border-input accent-primary"
                  checked={sub.isCompleted}
                  disabled={isLocked || toggleSubtopicMutation.isPending}
                  onChange={(e) =>
                    toggleSubtopicMutation.mutate({ subtopicId: sub.id, completed: e.target.checked })
                  }
                />
                <div className="flex-1 space-y-1">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className={cn('font-medium', sub.isCompleted && 'line-through text-muted-foreground')}>
                      {sub.title}
                    </span>
                    <span className="text-xs text-muted-foreground">{sub.estimatedMinutes} min</span>
                  </div>
                  {sub.description && <p className="text-xs text-muted-foreground">{sub.description}</p>}
                </div>
              </label>
            ))}
          </div>
        </CardContent>
      </Card>

      {/* Resources & Revision Notes */}
      <div className="grid gap-6 md:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle className="text-base">Curated Learning Resources</CardTitle>
          </CardHeader>
          <CardContent>
            {topic.resources.length === 0 ? (
              <p className="text-sm text-muted-foreground">No curated links attached to this topic yet.</p>
            ) : (
              <div className="space-y-2">
                {topic.resources.map((res) => (
                  <a
                    key={res.id}
                    href={res.url}
                    target="_blank"
                    rel="noreferrer"
                    className="flex items-center justify-between rounded-md border p-3 text-sm hover:border-primary hover:text-primary"
                  >
                    <div>
                      <p className="font-medium">{res.title}</p>
                      <p className="text-xs text-muted-foreground">
                        {res.resourceType} · {res.difficulty}
                      </p>
                    </div>
                    <ExternalLink className="h-4 w-4 shrink-0" />
                  </a>
                ))}
              </div>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle className="text-base">Revision Notes</CardTitle>
            <CardDescription>Saved to your Completed Vault for quick interview revision.</CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            <Textarea
              value={notesDraft}
              onChange={(e) => setNotesDraft(e.target.value)}
              placeholder="Write key takeaways, edge cases, or interview talking points..."
              rows={5}
            />
            <Button
              type="button"
              size="sm"
              disabled={saveNotesMutation.isPending}
              onClick={() => saveNotesMutation.mutate()}
            >
              <Save className="h-4 w-4" />
              {saveNotesMutation.isPending ? 'Saving...' : 'Save Revision Notes'}
            </Button>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
