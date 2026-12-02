import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CheckCircle2, FileCheck, Layers, Plus, Power, Rocket } from 'lucide-react';
import { adminSyllabusApi } from '@/features/admin/adminSyllabusApi';
import { ApiClientError } from '@/lib/apiClient';
import { ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Select, Textarea } from '@/components/ui/form-controls';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import type { SyllabusValidationReportDto } from '@/types/api';

export function AdminVersionsPage() {
  const queryClient = useQueryClient();
  const [versionCode, setVersionCode] = useState('');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [cloneFromVersionId, setCloneFromVersionId] = useState('');

  const [validationReport, setValidationReport] = useState<SyllabusValidationReportDto | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const versionsQuery = useQuery({
    queryKey: ['admin', 'versions'],
    queryFn: adminSyllabusApi.listSyllabusVersions,
  });

  const invalidate = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['admin', 'versions'] }),
      queryClient.invalidateQueries({ queryKey: ['domains'] }),
      queryClient.invalidateQueries({ queryKey: ['roadmap'] }),
    ]);
  };

  const createMutation = useMutation({
    mutationFn: adminSyllabusApi.createSyllabusVersion,
    onSuccess: async (created) => {
      setErrorMsg(null);
      setFeedback(`Created DRAFT syllabus version "${created.versionCode}".`);
      setVersionCode('');
      setTitle('');
      setDescription('');
      await invalidate();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to create version.');
    },
  });

  const validateMutation = useMutation({
    mutationFn: adminSyllabusApi.validateSyllabusVersion,
    onSuccess: (report) => {
      setErrorMsg(null);
      setValidationReport(report);
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Validation check failed.');
    },
  });

  const publishMutation = useMutation({
    mutationFn: adminSyllabusApi.publishSyllabusVersion,
    onSuccess: async (published) => {
      setErrorMsg(null);
      setFeedback(`Published syllabus version "${published.versionCode}".`);
      await invalidate();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Publication failed validation.');
    },
  });

  const deactivateMutation = useMutation({
    mutationFn: adminSyllabusApi.deactivateSyllabusVersion,
    onSuccess: async (archived) => {
      setErrorMsg(null);
      setFeedback(`Deactivated syllabus version "${archived.versionCode}".`);
      await invalidate();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to deactivate version.');
    },
  });

  const handleCreate = (e: FormEvent) => {
    e.preventDefault();
    createMutation.mutate({
      versionCode,
      title,
      description: description || undefined,
      cloneFromVersionId: cloneFromVersionId || undefined,
    });
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
          <Layers className="h-6 w-6 text-primary" />
          Syllabus Versions & Validation
        </h1>
        <p className="text-sm text-muted-foreground">
          Manage DRAFT, PUBLISHED, and ARCHIVED syllabus versions. Students only read PUBLISHED versions.
        </p>
      </div>

      {feedback && <Alert variant="success">{feedback}</Alert>}
      {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

      <div className="grid gap-6 lg:grid-cols-5">
        <Card className="lg:col-span-2">
          <CardHeader>
            <CardTitle className="text-base">Create Draft Version</CardTitle>
            <CardDescription>Optionally clone domain-topic mappings from an existing version.</CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleCreate} className="space-y-4">
              <div className="space-y-1.5">
                <Label htmlFor="ver-code">Version Code</Label>
                <Input
                  id="ver-code"
                  value={versionCode}
                  onChange={(e) => setVersionCode(e.target.value)}
                  placeholder="e.g. v1.1.0"
                  required
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="ver-title">Title</Label>
                <Input
                  id="ver-title"
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="2026 Placement Curriculum Update"
                  required
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="ver-desc">Description</Label>
                <Textarea
                  id="ver-desc"
                  rows={2}
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="ver-clone">Clone Mappings From (Optional)</Label>
                <Select
                  id="ver-clone"
                  value={cloneFromVersionId}
                  onChange={(e) => setCloneFromVersionId(e.target.value)}
                >
                  <option value="">Start empty draft</option>
                  {(versionsQuery.data ?? []).map((v) => (
                    <option key={v.id} value={v.id}>
                      {v.versionCode} ({v.status})
                    </option>
                  ))}
                </Select>
              </div>
              <Button type="submit" disabled={createMutation.isPending}>
                <Plus className="h-4 w-4" />
                Create Draft
              </Button>
            </form>
          </CardContent>
        </Card>

        <div className="space-y-4 lg:col-span-3">
          {versionsQuery.isLoading && <LoadingState message="Loading syllabus versions..." />}
          {versionsQuery.isError && (
            <ErrorState error={versionsQuery.error} onRetry={() => versionsQuery.refetch()} />
          )}

          {versionsQuery.data?.map((v) => (
            <Card key={v.id}>
              <CardContent className="space-y-3 pt-5">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="font-mono font-semibold">{v.versionCode}</span>
                      <Badge
                        variant={
                          v.status === 'PUBLISHED'
                            ? 'success'
                            : v.status === 'DRAFT'
                              ? 'warning'
                              : 'secondary'
                        }
                      >
                        {v.status}
                      </Badge>
                    </div>
                    <p className="mt-0.5 text-sm font-medium">{v.title}</p>
                    {v.description && <p className="text-xs text-muted-foreground">{v.description}</p>}
                    <p className="mt-1 text-xs text-muted-foreground">
                      {v.mappedTopicCount} domain-topic mappings
                      {v.publishedAt ? ` · Published ${new Date(v.publishedAt).toLocaleString()}` : ''}
                    </p>
                  </div>

                  <div className="flex flex-wrap gap-2">
                    <Button
                      type="button"
                      size="sm"
                      variant="outline"
                      onClick={() => validateMutation.mutate(v.id)}
                    >
                      <FileCheck className="h-3.5 w-3.5" />
                      Validate
                    </Button>
                    {v.status !== 'ARCHIVED' && (
                      <>
                        {v.status === 'DRAFT' && (
                          <Button
                            type="button"
                            size="sm"
                            disabled={publishMutation.isPending}
                            onClick={() => publishMutation.mutate(v.id)}
                          >
                            <Rocket className="h-3.5 w-3.5" />
                            Publish
                          </Button>
                        )}
                        <Button
                          type="button"
                          size="sm"
                          variant="ghost"
                          disabled={deactivateMutation.isPending}
                          onClick={() => deactivateMutation.mutate(v.id)}
                        >
                          <Power className="h-3.5 w-3.5" />
                          Deactivate
                        </Button>
                      </>
                    )}
                  </div>
                </div>
              </CardContent>
            </Card>
          ))}

          {validationReport && (
            <Card className={validationReport.valid ? 'border-emerald-500/40' : 'border-destructive/40'}>
              <CardHeader className="pb-2">
                <CardTitle className="flex items-center gap-2 text-base">
                  <CheckCircle2
                    className={
                      validationReport.valid
                        ? 'h-4 w-4 text-emerald-600'
                        : 'h-4 w-4 text-destructive'
                    }
                  />
                  Validation Report: {validationReport.versionCode} (
                  {validationReport.valid ? 'VALID' : `${validationReport.issues.length} Issue(s)`})
                </CardTitle>
                <CardDescription>
                  Checked {validationReport.mappedDomainTopicCount} mappings across{' '}
                  {validationReport.uniqueTopicCount} unique canonical topics.
                </CardDescription>
              </CardHeader>
              <CardContent>
                {validationReport.valid ? (
                  <p className="text-sm text-emerald-700 dark:text-emerald-300">
                    All validation checks passed (subtopics present, weights &gt; 0, acyclic prerequisites, valid ordering).
                  </p>
                ) : (
                  <ul className="space-y-2 text-xs">
                    {validationReport.issues.map((issue, idx) => (
                      <li key={idx} className="rounded border border-destructive/30 bg-destructive/5 p-2.5">
                        <span className="font-mono font-semibold text-destructive">{issue.code}</span>:{' '}
                        {issue.message}
                      </li>
                    ))}
                  </ul>
                )}
              </CardContent>
            </Card>
          )}
        </div>
      </div>
    </div>
  );
}
