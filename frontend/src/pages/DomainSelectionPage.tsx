import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowRight, CheckCircle2, Layers, Lock, Plus, Trash2 } from 'lucide-react';
import { domainsApi } from '@/features/domains/domainsApi';
import { ApiClientError } from '@/lib/apiClient';
import { AsyncBoundaryEmptyNotice } from '@/features/domains/DomainSelectionHelpers';
import { LoadingState, ErrorState } from '@/components/shared/AsyncBoundary';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { ProgressBar } from '@/components/shared/ProgressBar';

export function DomainSelectionPage() {
  const queryClient = useQueryClient();
  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set());
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const domainsQuery = useQuery({
    queryKey: ['domains', 'active'],
    queryFn: domainsApi.listActiveDomains,
  });

  const myDomainsQuery = useQuery({
    queryKey: ['domains', 'me'],
    queryFn: domainsApi.getMyDomains,
  });

  useEffect(() => {
    if (myDomainsQuery.data) {
      setSelectedIds(new Set(myDomainsQuery.data.map((d) => d.domainId)));
    }
  }, [myDomainsQuery.data]);

  const invalidateDomainAndRoadmapQueries = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['domains', 'me'] }),
      queryClient.invalidateQueries({ queryKey: ['roadmap'] }),
      queryClient.invalidateQueries({ queryKey: ['progress', 'readiness'] }),
    ]);
  };

  const saveSelectionMutation = useMutation({
    mutationFn: (domainIds: string[]) =>
      domainsApi.replaceMyDomains(domainIds.map((domainId) => ({ domainId }))),
    onSuccess: async () => {
      setErrorMessage(null);
      setStatusMessage(
        'Roadmap tracks updated. Common Foundation remains active and canonical topic progress is preserved.'
      );
      await invalidateDomainAndRoadmapQueries();
    },
    onError: (err) => {
      setStatusMessage(null);
      setErrorMessage(err instanceof ApiClientError ? err.message : 'Failed to update enrolled domains.');
    },
  });

  const enrollSingleMutation = useMutation({
    mutationFn: (domainId: string) => domainsApi.enrollDomain(domainId),
    onSuccess: async (enrolled) => {
      setErrorMessage(null);
      setStatusMessage(`Added "${enrolled.name}" to your roadmap.`);
      await invalidateDomainAndRoadmapQueries();
    },
    onError: (err) => {
      setStatusMessage(null);
      setErrorMessage(err instanceof ApiClientError ? err.message : 'Could not add domain.');
    },
  });

  const removeSingleMutation = useMutation({
    mutationFn: (domainId: string) => domainsApi.removeDomain(domainId),
    onSuccess: async () => {
      setErrorMessage(null);
      setStatusMessage('Domain removed. Your completed canonical topic progress remains safely preserved.');
      await invalidateDomainAndRoadmapQueries();
    },
    onError: (err) => {
      setStatusMessage(null);
      setErrorMessage(err instanceof ApiClientError ? err.message : 'Could not remove domain.');
    },
  });

  if (domainsQuery.isLoading || myDomainsQuery.isLoading) {
    return <LoadingState message="Loading career domains and enrollments..." />;
  }

  if (domainsQuery.isError || myDomainsQuery.isError) {
    return (
      <ErrorState
        error={domainsQuery.error || myDomainsQuery.error}
        fallbackMessage="Could not load available domains."
        onRetry={() => {
          domainsQuery.refetch();
          myDomainsQuery.refetch();
        }}
      />
    );
  }

  const allDomains = domainsQuery.data ?? [];
  const enrolledMap = new Map((myDomainsQuery.data ?? []).map((d) => [d.domainId, d]));
  const mandatoryDomains = allDomains.filter((d) => d.mandatory);
  const careerDomains = allDomains.filter((d) => !d.mandatory);

  const toggleSelection = (domainId: string, mandatory: boolean) => {
    if (mandatory) return;
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(domainId)) {
        next.delete(domainId);
      } else {
        next.add(domainId);
      }
      return next;
    });
  };

  const handleSaveBatch = () => {
    const optionalSelected = careerDomains
      .filter((d) => selectedIds.has(d.id))
      .map((d) => d.id);
    saveSelectionMutation.mutate(optionalSelected);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">Career Domains & Tracks</h1>
          <p className="text-sm text-muted-foreground">
            Choose one or more target career tracks. Common Foundation is automatically included for every student.
          </p>
        </div>
        <Button asChild>
          <Link to="/app/roadmap">
            Open My Roadmaps
            <ArrowRight className="h-4 w-4" />
          </Link>
        </Button>
      </div>

      {statusMessage && <Alert variant="success">{statusMessage}</Alert>}
      {errorMessage && <Alert variant="destructive">{errorMessage}</Alert>}

      <Alert variant="default">
        <div className="flex flex-col gap-1 text-xs sm:text-sm">
          <span className="font-medium">Shared Topics & Progress Preservation</span>
          <span className="text-muted-foreground">
            Canonical topics like OOP, SQL, Git, and Docker are shared across tracks without duplication.
            Removing a domain never deletes your completed topic or subtopic progress.
          </span>
        </div>
      </Alert>

      {/* Common Foundation Section */}
      <section className="space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="text-sm font-semibold uppercase tracking-wider text-muted-foreground">
            Mandatory Core Foundation
          </h2>
          <Badge variant="secondary">Auto-Enrolled</Badge>
        </div>
        <div className="grid gap-4">
          {mandatoryDomains.map((domain) => {
            const enrolled = enrolledMap.get(domain.id);
            return (
              <Card key={domain.id} className="border-primary/40 bg-primary/5">
                <CardHeader className="pb-3">
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div className="space-y-1">
                      <CardTitle className="flex items-center gap-2 text-lg">
                        <Lock className="h-4 w-4 text-primary" />
                        {domain.name}
                        <Badge variant="default">Required</Badge>
                      </CardTitle>
                      <CardDescription>{domain.description}</CardDescription>
                    </div>
                    <div className="text-right text-xs text-muted-foreground">
                      <div>{domain.topicCount} canonical topics</div>
                      <div>Default weight {domain.defaultReadinessWeight}x</div>
                    </div>
                  </div>
                </CardHeader>
                {enrolled && (
                  <CardContent className="space-y-2 pt-0">
                    <div className="flex items-center justify-between text-xs">
                      <span className="text-muted-foreground">Track Readiness</span>
                      <span className="font-mono font-medium">{enrolled.readinessPercent.toFixed(1)}%</span>
                    </div>
                    <ProgressBar value={enrolled.readinessPercent} label={`${domain.name} readiness`} />
                  </CardContent>
                )}
              </Card>
            );
          })}
        </div>
      </section>

      {/* Selectable Career Domains */}
      <section className="space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-sm font-semibold uppercase tracking-wider text-muted-foreground">
              Career Specialization Tracks
            </h2>
            <p className="text-xs text-muted-foreground">
              Select multiple domains or add/remove tracks anytime.
            </p>
          </div>
          <Button
            type="button"
            onClick={handleSaveBatch}
            disabled={saveSelectionMutation.isPending}
          >
            <Layers className="h-4 w-4" />
            {saveSelectionMutation.isPending ? 'Saving Tracks...' : 'Save Selected Domains'}
          </Button>
        </div>

        {careerDomains.length === 0 ? (
          <AsyncBoundaryEmptyNotice />
        ) : (
          <div className="grid gap-4 md:grid-cols-2">
            {careerDomains.map((domain) => {
              const isSelected = selectedIds.has(domain.id);
              const enrolled = enrolledMap.get(domain.id);
              const isEnrolled = Boolean(enrolled);

              return (
                <Card
                  key={domain.id}
                  className={
                    isSelected
                      ? 'border-primary ring-1 ring-primary/30 transition-colors'
                      : 'transition-colors hover:border-foreground/30'
                  }
                >
                  <CardHeader className="pb-3">
                    <div className="flex items-start justify-between gap-3">
                      <label className="flex cursor-pointer items-start gap-3">
                        <input
                          type="checkbox"
                          className="mt-1 h-4 w-4 rounded border-input accent-primary"
                          checked={isSelected}
                          onChange={() => toggleSelection(domain.id, domain.mandatory)}
                          aria-label={`Select ${domain.name}`}
                        />
                        <div className="space-y-1">
                          <CardTitle className="flex flex-wrap items-center gap-2 text-base">
                            <span>{domain.name}</span>
                            {isEnrolled && (
                              <Badge variant="success" className="gap-1">
                                <CheckCircle2 className="h-3 w-3" />
                                Enrolled
                              </Badge>
                            )}
                          </CardTitle>
                          <CardDescription className="text-xs leading-relaxed">
                            {domain.description}
                          </CardDescription>
                        </div>
                      </label>
                    </div>
                  </CardHeader>
                  <CardContent className="space-y-3 pt-0">
                    <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-muted-foreground">
                      <span>{domain.topicCount} topics</span>
                      <span>Total weight: {domain.totalWeight}</span>
                      <span>Priority: {domain.defaultReadinessWeight}x</span>
                    </div>

                    {enrolled && (
                      <div className="space-y-1.5">
                        <div className="flex items-center justify-between text-xs">
                          <span className="text-muted-foreground">Track Readiness</span>
                          <span className="font-mono font-medium">
                            {enrolled.readinessPercent.toFixed(1)}%
                          </span>
                        </div>
                        <ProgressBar value={enrolled.readinessPercent} label={`${domain.name} readiness`} />
                      </div>
                    )}

                    <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
                      {!isEnrolled ? (
                        <Button
                          type="button"
                          size="sm"
                          variant="outline"
                          disabled={enrollSingleMutation.isPending}
                          onClick={() => enrollSingleMutation.mutate(domain.id)}
                        >
                          <Plus className="h-3.5 w-3.5" />
                          Add to Roadmap
                        </Button>
                      ) : (
                        <>
                          <Button asChild size="sm" variant="secondary">
                            <Link to={`/app/roadmap/tracks/${domain.id}`}>View Track</Link>
                          </Button>
                          <Button
                            type="button"
                            size="sm"
                            variant="ghost"
                            className="text-destructive hover:text-destructive"
                            disabled={removeSingleMutation.isPending}
                            onClick={() => removeSingleMutation.mutate(domain.id)}
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                            Remove
                          </Button>
                        </>
                      )}
                    </div>
                  </CardContent>
                </Card>
              );
            })}
          </div>
        )}
      </section>
    </div>
  );
}
