import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Briefcase, Calendar, ExternalLink, History, MapPin, Plus, Search, Trash2, X } from 'lucide-react';
import { applicationsApi } from '@/features/applications/applicationsApi';
import { applicationFormSchema, type ApplicationFormValues } from '@/features/applications/applicationSchemas';
import { domainsApi } from '@/features/domains/domainsApi';
import { resumeApi } from '@/features/resume/resumeApi';
import { ApiClientError } from '@/lib/apiClient';
import { ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Select, Textarea } from '@/components/ui/form-controls';
import type { ApplicationStage, ApplicationSummaryDto } from '@/types/api';

const STAGES: { key: ApplicationStage; label: string }[] = [
  { key: 'WISHLIST', label: 'Wishlist' },
  { key: 'APPLIED', label: 'Applied' },
  { key: 'ONLINE_ASSESSMENT', label: 'Online Assessment' },
  { key: 'INTERVIEW', label: 'Interview' },
  { key: 'OFFER', label: 'Offer' },
  { key: 'REJECTED', label: 'Rejected' },
];

export function ApplicationsPage() {
  const queryClient = useQueryClient();
  const [search, setSearch] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [editingApp, setEditingApp] = useState<ApplicationSummaryDto | null>(null);
  const [selectedAppId, setSelectedAppId] = useState<string | null>(null);
  const [transitionNote, setTransitionNote] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const appsQuery = useQuery({
    queryKey: ['applications', search],
    queryFn: () => applicationsApi.list(search.trim() ? { search: search.trim() } : undefined),
  });

  const detailQuery = useQuery({
    queryKey: ['applications', 'detail', selectedAppId],
    queryFn: () => applicationsApi.getDetail(selectedAppId!),
    enabled: Boolean(selectedAppId),
  });

  const domainsQuery = useQuery({
    queryKey: ['domains', 'me'],
    queryFn: domainsApi.getMyDomains,
    retry: false,
  });

  const resumesQuery = useQuery({
    queryKey: ['resumes'],
    queryFn: resumeApi.listResumes,
    retry: false,
  });

  const form = useForm<ApplicationFormValues>({
    resolver: zodResolver(applicationFormSchema),
    defaultValues: {
      companyName: '',
      roleTitle: '',
      stage: 'WISHLIST',
      domainId: '',
      resumeId: '',
      jobUrl: '',
      location: '',
      ctcOrStipend: '',
      appliedDate: '',
      nextActionDate: '',
      notes: '',
    },
  });

  const invalidateAll = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['applications'] }),
      queryClient.invalidateQueries({ queryKey: ['notifications'] }),
      queryClient.invalidateQueries({ queryKey: ['analytics'] }),
    ]);
  };

  const saveMutation = useMutation({
    mutationFn: (vals: ApplicationFormValues) => {
      if (editingApp) {
        return applicationsApi.update(editingApp.id, {
          companyName: vals.companyName,
          roleTitle: vals.roleTitle,
          domainId: vals.domainId || undefined,
          clearDomain: !vals.domainId,
          resumeId: vals.resumeId || undefined,
          clearResume: !vals.resumeId,
          jobUrl: vals.jobUrl || undefined,
          location: vals.location || undefined,
          ctcOrStipend: vals.ctcOrStipend || undefined,
          appliedDate: vals.appliedDate || undefined,
          nextActionDate: vals.nextActionDate || undefined,
          notes: vals.notes || undefined,
        });
      }
      return applicationsApi.create({
        companyName: vals.companyName,
        roleTitle: vals.roleTitle,
        stage: vals.stage,
        domainId: vals.domainId || undefined,
        resumeId: vals.resumeId || undefined,
        jobUrl: vals.jobUrl || undefined,
        location: vals.location || undefined,
        ctcOrStipend: vals.ctcOrStipend || undefined,
        appliedDate: vals.appliedDate || undefined,
        nextActionDate: vals.nextActionDate || undefined,
        notes: vals.notes || undefined,
      });
    },
    onSuccess: async () => {
      setErrorMsg(null);
      setModalOpen(false);
      setEditingApp(null);
      form.reset();
      await invalidateAll();
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Could not save application');
    },
  });

  const moveStageMutation = useMutation({
    mutationFn: ({ id, stage, note }: { id: string; stage: ApplicationStage; note?: string }) =>
      applicationsApi.moveStage(id, { stage, note }),
    onSuccess: async (_, vars) => {
      setErrorMsg(null);
      setTransitionNote('');
      await Promise.all([
        invalidateAll(),
        queryClient.invalidateQueries({ queryKey: ['applications', 'detail', vars.id] }),
      ]);
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to update application stage');
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => applicationsApi.remove(id),
    onSuccess: async () => {
      setErrorMsg(null);
      setSelectedAppId(null);
      await invalidateAll();
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to delete application');
    },
  });

  const openCreateModal = () => {
    setEditingApp(null);
    setErrorMsg(null);
    form.reset({
      companyName: '',
      roleTitle: '',
      stage: 'WISHLIST',
      domainId: '',
      resumeId: '',
      jobUrl: '',
      location: '',
      ctcOrStipend: '',
      appliedDate: '',
      nextActionDate: '',
      notes: '',
    });
    setModalOpen(true);
  };

  const openEditModal = (app: ApplicationSummaryDto) => {
    setEditingApp(app);
    setErrorMsg(null);
    form.reset({
      companyName: app.companyName,
      roleTitle: app.roleTitle,
      stage: app.stage,
      domainId: app.domainId ?? '',
      resumeId: app.resumeId ?? '',
      jobUrl: app.jobUrl ?? '',
      location: app.location ?? '',
      ctcOrStipend: app.ctcOrStipend ?? '',
      appliedDate: app.appliedDate ?? '',
      nextActionDate: app.nextActionDate ?? '',
      notes: app.notes ?? '',
    });
    setModalOpen(true);
  };

  if (appsQuery.isLoading) {
    return <LoadingState message="Loading Kanban job tracker..." />;
  }

  if (appsQuery.isError) {
    return (
      <ErrorState
        error={appsQuery.error}
        fallbackMessage="Could not load job applications."
        onRetry={() => appsQuery.refetch()}
      />
    );
  }

  const apps = appsQuery.data ?? [];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
            <Briefcase className="h-6 w-6 text-primary" />
            Job Application Kanban
          </h1>
          <p className="text-sm text-muted-foreground">
            Track placement opportunities across stages with immutable event timelines.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <div className="relative">
            <Search className="pointer-events-none absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
            <Input
              className="pl-8 w-56"
              placeholder="Filter company or role..."
              aria-label="Filter applications"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </div>
          <Button type="button" onClick={openCreateModal}>
            <Plus className="h-4 w-4" />
            Add Application
          </Button>
        </div>
      </div>

      {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

      {/* 6-Stage Kanban Board */}
      <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
        {STAGES.map((stageMeta) => {
          const cards = apps.filter((a) => a.stage === stageMeta.key);
          return (
            <Card key={stageMeta.key} className="flex flex-col bg-muted/20">
              <CardHeader className="pb-2">
                <div className="flex items-center justify-between">
                  <CardTitle className="text-sm font-semibold">{stageMeta.label}</CardTitle>
                  <Badge variant="secondary" className="font-mono text-xs">
                    {cards.length}
                  </Badge>
                </div>
              </CardHeader>

              <CardContent className="flex-1 space-y-2.5">
                {cards.length === 0 ? (
                  <p className="rounded border border-dashed p-3 text-center text-xs text-muted-foreground">
                    No applications in {stageMeta.label}
                  </p>
                ) : (
                  cards.map((app) => (
                    <div key={app.id} className="space-y-2 rounded-md border bg-card p-3 shadow-sm">
                      <button
                        type="button"
                        onClick={() => setSelectedAppId(app.id)}
                        className="w-full text-left"
                      >
                        <p className="font-semibold text-sm text-foreground">{app.companyName}</p>
                        <p className="text-xs text-muted-foreground">{app.roleTitle}</p>
                        <div className="mt-1.5 flex flex-wrap gap-1.5 text-[11px] text-muted-foreground">
                          {app.location && (
                            <span className="inline-flex items-center gap-0.5">
                              <MapPin className="h-3 w-3" /> {app.location}
                            </span>
                          )}
                          {app.resumeFilename && <Badge variant="outline">{app.resumeFilename}</Badge>}
                        </div>
                      </button>

                      <div className="flex items-center justify-between gap-2 border-t pt-2">
                        <Select
                          aria-label={`Move ${app.companyName} stage`}
                          value={app.stage}
                          onChange={(e) =>
                            moveStageMutation.mutate({
                              id: app.id,
                              stage: e.target.value as ApplicationStage,
                            })
                          }
                          className="h-7 text-xs"
                        >
                          {STAGES.map((s) => (
                            <option key={s.key} value={s.key}>
                              {s.label}
                            </option>
                          ))}
                        </Select>
                        <Button
                          type="button"
                          size="sm"
                          variant="ghost"
                          onClick={() => setSelectedAppId(app.id)}
                        >
                          <History className="h-3.5 w-3.5" />
                          Timeline
                        </Button>
                      </div>
                    </div>
                  ))
                )}
              </CardContent>
            </Card>
          );
        })}
      </div>

      {/* Create / Edit Application Modal */}
      {modalOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
          role="dialog"
          aria-modal="true"
          aria-label={editingApp ? 'Edit Application' : 'Add Application'}
        >
          <Card className="max-h-[90vh] w-full max-w-lg overflow-y-auto">
            <CardHeader className="flex flex-row items-center justify-between pb-3">
              <div>
                <CardTitle className="text-base">
                  {editingApp ? `Edit ${editingApp.companyName}` : 'Add Job Application'}
                </CardTitle>
                <CardDescription className="text-xs">
                  Link your target track and uploaded resume.
                </CardDescription>
              </div>
              <Button type="button" size="icon" variant="ghost" onClick={() => setModalOpen(false)}>
                <X className="h-4 w-4" />
              </Button>
            </CardHeader>
            <CardContent>
              <form onSubmit={form.handleSubmit((vals) => saveMutation.mutate(vals))} className="space-y-3">
                <div className="grid gap-3 sm:grid-cols-2">
                  <div className="space-y-1">
                    <Label htmlFor="app-company">Company Name</Label>
                    <Input id="app-company" placeholder="e.g., Atlassian" {...form.register('companyName')} />
                    {form.formState.errors.companyName && (
                      <p className="text-xs text-destructive">{form.formState.errors.companyName.message}</p>
                    )}
                  </div>
                  <div className="space-y-1">
                    <Label htmlFor="app-role">Role Title</Label>
                    <Input id="app-role" placeholder="e.g., SDE-1" {...form.register('roleTitle')} />
                    {form.formState.errors.roleTitle && (
                      <p className="text-xs text-destructive">{form.formState.errors.roleTitle.message}</p>
                    )}
                  </div>
                </div>

                {!editingApp && (
                  <div className="space-y-1">
                    <Label htmlFor="app-stage">Initial Stage</Label>
                    <Select id="app-stage" {...form.register('stage')}>
                      {STAGES.map((s) => (
                        <option key={s.key} value={s.key}>
                          {s.label}
                        </option>
                      ))}
                    </Select>
                  </div>
                )}

                <div className="grid gap-3 sm:grid-cols-2">
                  <div className="space-y-1">
                    <Label htmlFor="app-domain">Track (Optional)</Label>
                    <Select id="app-domain" {...form.register('domainId')}>
                      <option value="">None</option>
                      {(domainsQuery.data ?? []).map((d) => (
                        <option key={d.domainId} value={d.domainId}>
                          {d.name}
                        </option>
                      ))}
                    </Select>
                  </div>
                  <div className="space-y-1">
                    <Label htmlFor="app-resume">Attached Resume (Optional)</Label>
                    <Select id="app-resume" {...form.register('resumeId')}>
                      <option value="">None</option>
                      {(resumesQuery.data ?? []).map((r) => (
                        <option key={r.id} value={r.id}>
                          {r.originalFilename}
                        </option>
                      ))}
                    </Select>
                  </div>
                </div>

                <div className="grid gap-3 sm:grid-cols-2">
                  <div className="space-y-1">
                    <Label htmlFor="app-location">Location</Label>
                    <Input id="app-location" placeholder="Bengaluru / Remote" {...form.register('location')} />
                  </div>
                  <div className="space-y-1">
                    <Label htmlFor="app-ctc">CTC / Stipend</Label>
                    <Input id="app-ctc" placeholder="e.g., 18 LPA" {...form.register('ctcOrStipend')} />
                  </div>
                </div>

                <div className="grid gap-3 sm:grid-cols-2">
                  <div className="space-y-1">
                    <Label htmlFor="app-url">Job Posting URL</Label>
                    <Input id="app-url" placeholder="https://..." {...form.register('jobUrl')} />
                    {form.formState.errors.jobUrl && (
                      <p className="text-xs text-destructive">{form.formState.errors.jobUrl.message}</p>
                    )}
                  </div>
                  <div className="space-y-1">
                    <Label htmlFor="app-next-date">Next Action Date</Label>
                    <Input id="app-next-date" type="date" {...form.register('nextActionDate')} />
                  </div>
                </div>

                <div className="space-y-1">
                  <Label htmlFor="app-notes">Notes</Label>
                  <Textarea id="app-notes" rows={3} placeholder="Referral contact, interview topics..." {...form.register('notes')} />
                </div>

                <div className="flex justify-end gap-2 pt-2">
                  <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>
                    Cancel
                  </Button>
                  <Button type="submit" disabled={saveMutation.isPending}>
                    {saveMutation.isPending ? 'Saving...' : 'Save Application'}
                  </Button>
                </div>
              </form>
            </CardContent>
          </Card>
        </div>
      )}

      {/* Detail & Immutable Event Timeline Drawer */}
      {selectedAppId && (
        <div
          className="fixed inset-0 z-50 flex justify-end bg-black/40"
          role="dialog"
          aria-modal="true"
          aria-label="Application Detail Timeline"
        >
          <div className="flex h-full w-full max-w-md flex-col overflow-y-auto border-l bg-card p-5 shadow-xl">
            <div className="flex items-start justify-between border-b pb-3">
              <div>
                <h2 className="text-lg font-bold">{detailQuery.data?.application.companyName ?? 'Loading...'}</h2>
                <p className="text-xs text-muted-foreground">{detailQuery.data?.application.roleTitle}</p>
              </div>
              <Button type="button" size="icon" variant="ghost" onClick={() => setSelectedAppId(null)}>
                <X className="h-4 w-4" />
              </Button>
            </div>

            {detailQuery.isLoading ? (
              <LoadingState message="Loading event timeline..." />
            ) : detailQuery.isError ? (
              <ErrorState error={detailQuery.error} fallbackMessage="Could not load application detail." />
            ) : detailQuery.data ? (
              <div className="mt-4 space-y-5 text-xs">
                <div className="flex flex-wrap gap-2">
                  <Badge>{detailQuery.data.application.stage}</Badge>
                  {detailQuery.data.application.domainName && (
                    <Badge variant="outline">{detailQuery.data.application.domainName}</Badge>
                  )}
                  {detailQuery.data.application.ctcOrStipend && (
                    <Badge variant="secondary">{detailQuery.data.application.ctcOrStipend}</Badge>
                  )}
                </div>

                <div className="space-y-1 text-muted-foreground">
                  {detailQuery.data.application.location && <p>Location: {detailQuery.data.application.location}</p>}
                  {detailQuery.data.application.resumeFilename && (
                    <p>Resume: {detailQuery.data.application.resumeFilename}</p>
                  )}
                  {detailQuery.data.application.nextActionDate && (
                    <p className="flex items-center gap-1">
                      <Calendar className="h-3.5 w-3.5" /> Next action: {detailQuery.data.application.nextActionDate}
                    </p>
                  )}
                  {detailQuery.data.application.jobUrl && (
                    <a
                      href={detailQuery.data.application.jobUrl}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="inline-flex items-center gap-1 text-primary underline"
                    >
                      Open Job Link <ExternalLink className="h-3 w-3" />
                    </a>
                  )}
                  {detailQuery.data.application.notes && (
                    <p className="mt-2 rounded bg-muted/40 p-2 text-foreground">{detailQuery.data.application.notes}</p>
                  )}
                </div>

                <div className="space-y-2 rounded border p-3">
                  <p className="font-semibold">Stage Transition with Note</p>
                  <Input
                    placeholder="Optional transition note..."
                    value={transitionNote}
                    onChange={(e) => setTransitionNote(e.target.value)}
                  />
                  <div className="flex flex-wrap gap-1.5">
                    {STAGES.map((s) => (
                      <Button
                        key={s.key}
                        type="button"
                        size="sm"
                        variant={detailQuery.data!.application.stage === s.key ? 'default' : 'outline'}
                        disabled={moveStageMutation.isPending}
                        onClick={() =>
                          moveStageMutation.mutate({
                            id: detailQuery.data!.application.id,
                            stage: s.key,
                            note: transitionNote.trim() || undefined,
                          })
                        }
                      >
                        {s.label}
                      </Button>
                    ))}
                  </div>
                </div>

                <div className="space-y-2">
                  <h3 className="flex items-center gap-1.5 font-semibold text-sm">
                    <History className="h-4 w-4 text-primary" />
                    Application Event History
                  </h3>
                  <div className="space-y-2 border-l-2 border-primary/30 pl-3">
                    {detailQuery.data.events.map((ev) => (
                      <div key={ev.id} className="space-y-0.5 rounded bg-muted/30 p-2">
                        <p className="font-medium text-foreground">
                          {ev.fromStage ? `${ev.fromStage} → ${ev.toStage}` : `CREATED (${ev.toStage})`}
                        </p>
                        {ev.note && <p className="text-muted-foreground">{ev.note}</p>}
                        <p className="text-[10px] text-muted-foreground">
                          {new Date(ev.createdAt).toLocaleString()}
                        </p>
                      </div>
                    ))}
                  </div>
                </div>

                <div className="flex justify-between border-t pt-3">
                  <Button
                    type="button"
                    size="sm"
                    variant="outline"
                    onClick={() => openEditModal(detailQuery.data!.application)}
                  >
                    Edit Details
                  </Button>
                  <Button
                    type="button"
                    size="sm"
                    variant="destructive"
                    disabled={deleteMutation.isPending}
                    onClick={() => deleteMutation.mutate(detailQuery.data!.application.id)}
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                    Delete
                  </Button>
                </div>
              </div>
            ) : null}
          </div>
        </div>
      )}
    </div>
  );
}
