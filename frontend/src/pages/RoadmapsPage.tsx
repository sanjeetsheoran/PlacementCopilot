import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Archive,
  CheckCircle2,
  ChevronDown,
  ChevronRight,
  Compass,
  ExternalLink,
  Flame,
  Lock,
  PlusCircle,
  Sparkles,
} from 'lucide-react';
import { domainsApi } from '@/features/domains/domainsApi';
import { roadmapApi, type RoadmapFilterStatus } from '@/features/roadmap/roadmapApi';
import { ApiClientError } from '@/lib/apiClient';
import { EmptyState, ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { ProgressBar } from '@/components/shared/ProgressBar';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { cn } from '@/lib/utils';
import type { RoadmapQueueItemDto } from '@/types/api';

const FILTER_OPTIONS: Array<{ value: RoadmapFilterStatus; label: string }> = [
  { value: 'ALL', label: 'All Topics' },
  { value: 'UNLOCKED', label: 'Available' },
  { value: 'IN_PROGRESS', label: 'In Progress' },
  { value: 'LOCKED', label: 'Locked' },
  { value: 'COMPLETED', label: 'Completed' },
];

export function RoadmapsPage() {
  const { domainId: routeDomainId } = useParams<{ domainId?: string }>();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [selectedDomainId, setSelectedDomainId] = useState<string | null>(routeDomainId ?? null);
  const [statusFilter, setStatusFilter] = useState<RoadmapFilterStatus>('ALL');
  const [expandedTopics, setExpandedTopics] = useState<Set<string>>(new Set());
  const [actionError, setActionError] = useState<string | null>(null);

  const myDomainsQuery = useQuery({
    queryKey: ['domains', 'me'],
    queryFn: domainsApi.getMyDomains,
  });

  const readinessQuery = useQuery({
    queryKey: ['progress', 'readiness'],
    queryFn: roadmapApi.getReadiness,
  });

  const recommendedQuery = useQuery({
    queryKey: ['roadmap', 'recommended'],
    queryFn: roadmapApi.getNextRecommended,
  });

  useEffect(() => {
    if (routeDomainId) {
      setSelectedDomainId(routeDomainId);
      return;
    }
    if (myDomainsQuery.data && myDomainsQuery.data.length > 0) {
      const stillEnrolled =
        selectedDomainId && myDomainsQuery.data.some((d) => d.domainId === selectedDomainId);
      if (!stillEnrolled) {
        const firstCareer = myDomainsQuery.data.find((d) => !d.mandatory) ?? myDomainsQuery.data[0];
        setSelectedDomainId(firstCareer.domainId);
      }
    }
  }, [routeDomainId, myDomainsQuery.data, selectedDomainId]);

  const queueQuery = useQuery({
    queryKey: ['roadmap', 'queue', selectedDomainId, statusFilter],
    queryFn: () => roadmapApi.getTrackQueue(selectedDomainId!, statusFilter),
    enabled: Boolean(selectedDomainId),
  });

  useEffect(() => {
    if (queueQuery.data?.currentFocusTopicId) {
      setExpandedTopics((prev) => {
        if (prev.has(queueQuery.data.currentFocusTopicId!)) return prev;
        const next = new Set(prev);
        next.add(queueQuery.data.currentFocusTopicId!);
        return next;
      });
    }
  }, [queueQuery.data?.currentFocusTopicId]);

  const invalidateProgress = async () => {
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
      setActionError(null);
      await invalidateProgress();
    },
    onError: (err) => {
      setActionError(err instanceof ApiClientError ? err.message : 'Failed to update subtopic.');
    },
  });

  const toggleTopicMutation = useMutation({
    mutationFn: ({ topicId, completed }: { topicId: string; completed: boolean }) =>
      roadmapApi.toggleTopic(topicId, completed),
    onSuccess: async () => {
      setActionError(null);
      await invalidateProgress();
    },
    onError: (err) => {
      setActionError(err instanceof ApiClientError ? err.message : 'Failed to update topic.');
    },
  });

  if (myDomainsQuery.isLoading || readinessQuery.isLoading) {
    return <LoadingState message="Building your personalized roadmap from database..." />;
  }

  if (myDomainsQuery.isError || readinessQuery.isError) {
    return (
      <ErrorState
        error={myDomainsQuery.error || readinessQuery.error}
        fallbackMessage="Could not load your roadmap enrollments."
        onRetry={() => {
          myDomainsQuery.refetch();
          readinessQuery.refetch();
        }}
      />
    );
  }

  const enrolled = myDomainsQuery.data ?? [];
  const commonFoundation = enrolled.find((d) => d.mandatory);
  const careerTracks = enrolled.filter((d) => !d.mandatory);
  const readiness = readinessQuery.data;

  const handleSelectTrack = (domainId: string) => {
    setSelectedDomainId(domainId);
    setActionError(null);
    if (routeDomainId) {
      navigate(`/app/roadmap/tracks/${domainId}`);
    }
  };

  const toggleExpand = (topicId: string) => {
    setExpandedTopics((prev) => {
      const next = new Set(prev);
      if (next.has(topicId)) {
        next.delete(topicId);
      } else {
        next.add(topicId);
      }
      return next;
    });
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">My Smart Roadmaps</h1>
          <p className="text-sm text-muted-foreground">
            Prerequisite-aware two-level study roadmap with deduplicated shared topics.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button asChild variant="outline" size="sm">
            <Link to="/app/domains">
              <PlusCircle className="h-4 w-4" />
              Manage Domains
            </Link>
          </Button>
          <Button asChild variant="outline" size="sm">
            <Link to="/app/vault">
              <Archive className="h-4 w-4" />
              Completed Vault
            </Link>
          </Button>
        </div>
      </div>

      {/* Overall Readiness Card */}
      {readiness && (
        <Card>
          <CardHeader className="pb-3">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <CardDescription>Overall Deduplicated Curriculum Readiness</CardDescription>
                <CardTitle className="mt-1 flex items-baseline gap-3 text-2xl font-bold">
                  <span className="font-mono">{readiness.overallReadinessPercent.toFixed(1)}%</span>
                  <span className="text-xs font-normal text-muted-foreground">
                    {readiness.completedUniqueTopicsCount} / {readiness.uniqueTopicsCount} unique canonical topics completed
                  </span>
                </CardTitle>
              </div>
              <Badge variant="outline" className="text-xs">
                Weighted: {readiness.completedUniqueWeight} / {readiness.totalUniqueWeight}
              </Badge>
            </div>
          </CardHeader>
          <CardContent className="space-y-2 pt-0">
            <ProgressBar value={readiness.overallReadinessPercent} label="Overall readiness" />
            <p className="text-xs text-muted-foreground">{readiness.disclaimer}</p>
          </CardContent>
        </Card>
      )}

      {/* Next Recommended Strip */}
      {recommendedQuery.data && recommendedQuery.data.length > 0 && (
        <section className="space-y-2">
          <h2 className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wider text-muted-foreground">
            <Sparkles className="h-3.5 w-3.5 text-primary" />
            Recommended Next Focus
          </h2>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {recommendedQuery.data.slice(0, 3).map((rec) => (
              <Link
                key={rec.topicId}
                to={`/app/roadmap/topics/${rec.topicId}`}
                className="group rounded-lg border bg-card p-3.5 transition-colors hover:border-primary/50"
              >
                <div className="flex items-center justify-between gap-2">
                  <Badge variant={rec.currentFocus ? 'default' : 'secondary'} className="text-[11px]">
                    {rec.currentFocus ? 'Current Focus' : rec.primaryDomainName}
                  </Badge>
                  <span className="font-mono text-xs text-muted-foreground">
                    {rec.completedSubtopics}/{rec.totalSubtopics}
                  </span>
                </div>
                <p className="mt-2 font-medium group-hover:text-primary">{rec.title}</p>
                <p className="mt-1 text-xs text-muted-foreground">
                  {rec.sharedDomainNames.length > 1
                    ? `Shared across ${rec.sharedDomainNames.length} tracks`
                    : rec.primaryDomainName}
                </p>
              </Link>
            ))}
          </div>
        </section>
      )}

      {/* Separate Common Foundation + Career Track Tabs */}
      <div className="space-y-3">
        {commonFoundation && (
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border bg-card p-3">
            <div className="flex items-center gap-2.5">
              <Badge variant="default">Core Foundation</Badge>
              <span className="text-sm font-medium">{commonFoundation.name}</span>
              <span className="font-mono text-xs text-muted-foreground">
                ({commonFoundation.readinessPercent.toFixed(1)}%)
              </span>
            </div>
            <Button
              type="button"
              size="sm"
              variant={selectedDomainId === commonFoundation.domainId ? 'default' : 'outline'}
              onClick={() => handleSelectTrack(commonFoundation.domainId)}
            >
              <Compass className="h-3.5 w-3.5" />
              {selectedDomainId === commonFoundation.domainId ? 'Viewing Foundation' : 'Open Foundation Track'}
            </Button>
          </div>
        )}

        <div className="flex flex-wrap items-center gap-2 border-b pb-3" role="tablist" aria-label="Career Track Tabs">
          {careerTracks.length === 0 ? (
            <span className="text-xs text-muted-foreground">
              No career specialization tracks selected yet.{' '}
              <Link to="/app/domains" className="text-primary underline">
                Select tracks
              </Link>
            </span>
          ) : (
            careerTracks.map((track) => {
              const active = selectedDomainId === track.domainId;
              return (
                <button
                  key={track.domainId}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  onClick={() => handleSelectTrack(track.domainId)}
                  className={cn(
                    'flex items-center gap-2 rounded-md border px-3 py-1.5 text-sm font-medium transition-colors',
                    active
                      ? 'border-primary bg-primary text-primary-foreground'
                      : 'border-border bg-card text-foreground hover:bg-muted'
                  )}
                >
                  <span>{track.name}</span>
                  <span className={cn('font-mono text-xs', active ? 'text-primary-foreground/90' : 'text-muted-foreground')}>
                    {track.readinessPercent.toFixed(0)}%
                  </span>
                </button>
              );
            })
          )}
        </div>
      </div>

      {actionError && <Alert variant="destructive">{actionError}</Alert>}

      {/* Active Track Study Queue */}
      {selectedDomainId && queueQuery.isLoading && (
        <LoadingState message="Evaluating prerequisites and loading track modules..." />
      )}

      {selectedDomainId && queueQuery.isError && (
        <ErrorState
          error={queueQuery.error}
          fallbackMessage="Failed to load track roadmap."
          onRetry={() => queueQuery.refetch()}
        />
      )}

      {queueQuery.data && (
        <div className="space-y-4">
          <Card>
            <CardContent className="space-y-3 pt-5">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <h2 className="text-lg font-semibold">{queueQuery.data.domain.name}</h2>
                  <p className="text-xs text-muted-foreground">{queueQuery.data.domain.description}</p>
                </div>
                <div className="flex flex-wrap items-center gap-2 text-xs">
                  <Badge variant="success">{queueQuery.data.completedTopics} Completed</Badge>
                  <Badge variant="default">{queueQuery.data.unlockedTopics} Available</Badge>
                  <Badge variant="secondary">{queueQuery.data.lockedTopics} Locked</Badge>
                </div>
              </div>
              <ProgressBar
                value={queueQuery.data.trackReadinessPercent}
                label={`${queueQuery.data.domain.name} readiness`}
              />
              <div className="flex flex-wrap gap-1.5 pt-1">
                {FILTER_OPTIONS.map((opt) => (
                  <Button
                    key={opt.value}
                    type="button"
                    size="sm"
                    variant={statusFilter === opt.value ? 'default' : 'outline'}
                    onClick={() => setStatusFilter(opt.value)}
                  >
                    {opt.label}
                  </Button>
                ))}
              </div>
            </CardContent>
          </Card>

          {queueQuery.data.queueItems.length === 0 ? (
            <EmptyState
              title="No topics match this filter"
              description="Try switching back to All Topics to see the full vertical roadmap for this track."
              action={
                statusFilter !== 'ALL' ? (
                  <Button type="button" variant="outline" size="sm" onClick={() => setStatusFilter('ALL')}>
                    Show All Topics
                  </Button>
                ) : undefined
              }
            />
          ) : (
            <div className="relative space-y-4 pl-6 before:absolute before:bottom-3 before:left-2.5 before:top-3 before:w-0.5 before:bg-border">
              {queueQuery.data.queueItems.map((item) => (
                <RoadmapStepperCard
                  key={item.topicId}
                  item={item}
                  expanded={expandedTopics.has(item.topicId)}
                  onToggleExpand={() => toggleExpand(item.topicId)}
                  onToggleSubtopic={(subtopicId, completed) =>
                    toggleSubtopicMutation.mutate({ subtopicId, completed })
                  }
                  onToggleTopic={(topicId, completed) =>
                    toggleTopicMutation.mutate({ topicId, completed })
                  }
                  busy={toggleSubtopicMutation.isPending || toggleTopicMutation.isPending}
                />
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
}

function RoadmapStepperCard({
  item,
  expanded,
  onToggleExpand,
  onToggleSubtopic,
  onToggleTopic,
  busy,
}: {
  item: RoadmapQueueItemDto;
  expanded: boolean;
  onToggleExpand: () => void;
  onToggleSubtopic: (subtopicId: string, completed: boolean) => void;
  onToggleTopic: (topicId: string, completed: boolean) => void;
  busy: boolean;
}) {
  const isCompleted = item.eligibilityStatus === 'COMPLETED';
  const isLocked = item.eligibilityStatus === 'LOCKED';
  const isFocus = item.currentFocus;

  return (
    <div className="relative">
      {/* Stepper Node */}
      <span
        className={cn(
          'absolute -left-6 top-5 flex h-5 w-5 items-center justify-center rounded-full border text-[11px] font-semibold',
          isCompleted && 'border-emerald-500 bg-emerald-500 text-white',
          isFocus && !isCompleted && 'border-primary bg-primary text-primary-foreground',
          isLocked && 'border-muted-foreground/40 bg-muted text-muted-foreground',
          !isCompleted && !isFocus && !isLocked && 'border-primary bg-background text-primary'
        )}
        aria-hidden="true"
      >
        {isCompleted ? '✓' : isLocked ? '•' : item.displayOrder}
      </span>

      <Card
        className={cn(
          'transition-colors',
          isFocus && 'border-primary ring-1 ring-primary/40',
          isCompleted && 'border-emerald-500/30 bg-emerald-500/[0.03]',
          isLocked && 'opacity-75 bg-muted/40'
        )}
      >
        <CardHeader className="pb-3">
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div className="space-y-1.5">
              <div className="flex flex-wrap items-center gap-2">
                {isFocus && (
                  <Badge variant="default" className="gap-1">
                    <Flame className="h-3 w-3" />
                    Current Focus
                  </Badge>
                )}
                {isCompleted && (
                  <Badge variant="success" className="gap-1">
                    <CheckCircle2 className="h-3 w-3" />
                    Completed
                  </Badge>
                )}
                {isLocked && (
                  <Badge variant="secondary" className="gap-1">
                    <Lock className="h-3 w-3" />
                    Locked
                  </Badge>
                )}
                {!isLocked && !isCompleted && item.progressStatus === 'IN_PROGRESS' && (
                  <Badge variant="warning">In Progress</Badge>
                )}
                <Badge variant="outline">{item.difficulty}</Badge>
                <span className="font-mono text-xs text-muted-foreground">
                  Weight {item.weight} · {item.estimatedHours}h
                </span>
              </div>

              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={onToggleExpand}
                  className="flex items-center gap-1.5 text-left text-base font-semibold hover:text-primary"
                  aria-expanded={expanded}
                >
                  {expanded ? (
                    <ChevronDown className="h-4 w-4 shrink-0" />
                  ) : (
                    <ChevronRight className="h-4 w-4 shrink-0" />
                  )}
                  <span>{item.title}</span>
                </button>
              </div>

              {item.description && (
                <p className="text-xs text-muted-foreground">{item.description}</p>
              )}

              {item.sharedDomainNames.length > 1 && (
                <p className="text-xs text-muted-foreground">
                  Canonical topic shared with: {item.sharedDomainNames.join(' · ')}
                </p>
              )}
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <span className="font-mono text-xs text-muted-foreground">
                {item.completedSubtopics}/{item.totalSubtopics} subtopics
              </span>
              <Button asChild size="sm" variant="outline">
                <Link to={`/app/roadmap/topics/${item.topicId}`}>Details</Link>
              </Button>
            </div>
          </div>

          {isLocked && item.lockExplanation && (
            <Alert variant="warning" className="mt-2 py-2 text-xs">
              <div className="flex flex-col gap-1">
                <span className="font-medium">{item.lockExplanation}</span>
                <div className="flex flex-wrap gap-1.5">
                  {item.blockingPrerequisites.map((pre) => (
                    <Link
                      key={pre.topicId}
                      to={`/app/roadmap/topics/${pre.topicId}`}
                      className="rounded bg-background/80 px-2 py-0.5 underline hover:text-primary"
                    >
                      Pending: {pre.title}
                    </Link>
                  ))}
                </div>
              </div>
            </Alert>
          )}
        </CardHeader>

        {expanded && (
          <CardContent className="space-y-4 border-t pt-4">
            <div className="space-y-2">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                  Subtopic Checklist (Level 2)
                </span>
                {!isLocked && (
                  <Button
                    type="button"
                    size="sm"
                    variant={isCompleted ? 'outline' : 'secondary'}
                    disabled={busy}
                    onClick={() => onToggleTopic(item.topicId, !isCompleted)}
                  >
                    {isCompleted ? 'Reopen Main Topic' : 'Mark Main Topic Complete'}
                  </Button>
                )}
              </div>

              <div className="divide-y rounded-md border">
                {item.subtopics.map((sub) => (
                  <label
                    key={sub.id}
                    className={cn(
                      'flex items-start gap-3 p-3 text-sm',
                      isLocked ? 'cursor-not-allowed opacity-60' : 'cursor-pointer hover:bg-muted/50'
                    )}
                  >
                    <input
                      type="checkbox"
                      className="mt-0.5 h-4 w-4 rounded border-input accent-primary"
                      checked={sub.isCompleted}
                      disabled={isLocked || busy}
                      onChange={(e) => onToggleSubtopic(sub.id, e.target.checked)}
                    />
                    <div className="flex-1 space-y-0.5">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <span className={cn('font-medium', sub.isCompleted && 'line-through text-muted-foreground')}>
                          {sub.title}
                        </span>
                        <span className="text-xs text-muted-foreground">{sub.estimatedMinutes} min</span>
                      </div>
                      {sub.description && (
                        <p className="text-xs text-muted-foreground">{sub.description}</p>
                      )}
                    </div>
                  </label>
                ))}
              </div>
            </div>

            {item.resources.length > 0 && (
              <div className="space-y-1.5">
                <span className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                  Learning Resources
                </span>
                <div className="flex flex-wrap gap-2">
                  {item.resources.map((res) => (
                    <a
                      key={res.id}
                      href={res.url}
                      target="_blank"
                      rel="noreferrer"
                      className="inline-flex items-center gap-1.5 rounded-md border bg-background px-2.5 py-1 text-xs hover:border-primary hover:text-primary"
                    >
                      <span>{res.title}</span>
                      <ExternalLink className="h-3 w-3" />
                    </a>
                  ))}
                </div>
              </div>
            )}
          </CardContent>
        )}
      </Card>
    </div>
  );
}
