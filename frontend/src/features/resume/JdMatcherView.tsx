import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { ArrowRight, BookOpen, Briefcase, CheckCircle2, XCircle } from 'lucide-react';
import { resumeApi } from '@/features/resume/resumeApi';
import { jdMatchSchema, type JdMatchFormValues } from '@/features/resume/resumeSchemas';
import { ApiClientError } from '@/lib/apiClient';
import { ProgressBar } from '@/components/shared/ProgressBar';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Textarea } from '@/components/ui/form-controls';
import type { ResumeJdMatchDto } from '@/types/api';

export function JdMatcherView({
  resumeId,
  resumeName,
  savedMatches,
  selectedMatchId,
}: {
  resumeId: string;
  resumeName: string;
  savedMatches: ResumeJdMatchDto[];
  selectedMatchId?: string | null;
}) {
  const queryClient = useQueryClient();
  const [latestMatch, setLatestMatch] = useState<ResumeJdMatchDto | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const form = useForm<JdMatchFormValues>({
    resolver: zodResolver(jdMatchSchema),
    defaultValues: { targetRole: '', companyName: '', jobDescriptionText: '' },
  });

  const matchMutation = useMutation({
    mutationFn: (vals: JdMatchFormValues) =>
      resumeApi.matchJobDescription(resumeId, {
        targetRole: vals.targetRole?.trim() || undefined,
        companyName: vals.companyName?.trim() || undefined,
        jobDescriptionText: vals.jobDescriptionText.trim(),
      }),
    onSuccess: async (data) => {
      setErrorMsg(null);
      setLatestMatch(data);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['resumes', 'detail', resumeId] }),
        queryClient.invalidateQueries({ queryKey: ['resumes', 'analyses'] }),
      ]);
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to match resume against JD');
    },
  });

  const selectedFromHistory = selectedMatchId
    ? savedMatches.find((m) => m.id === selectedMatchId) ?? null
    : null;
  const activeMatch =
    selectedFromHistory ??
    (latestMatch && latestMatch.resumeId === resumeId ? latestMatch : savedMatches[0] ?? null);

  return (
    <div className="space-y-4">
      {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="flex items-center gap-2 text-base">
            <Briefcase className="h-4 w-4 text-primary" />
            Resume vs. Job Description Matcher &mdash; {resumeName}
          </CardTitle>
          <CardDescription className="text-xs">
            Compare your resume against any JD and map missing skills directly to syllabus roadmap modules.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={form.handleSubmit((vals) => matchMutation.mutate(vals))} className="space-y-3">
            <div className="grid gap-3 sm:grid-cols-2">
              <div className="space-y-1">
                <Label htmlFor="jd-role">Target Role</Label>
                <Input id="jd-role" placeholder="e.g., Backend Software Engineer" {...form.register('targetRole')} />
              </div>
              <div className="space-y-1">
                <Label htmlFor="jd-company">Company</Label>
                <Input id="jd-company" placeholder="e.g., Acme Cloud" {...form.register('companyName')} />
              </div>
            </div>

            <div className="space-y-1">
              <Label htmlFor="jd-text">Job Description (min 50 characters)</Label>
              <Textarea
                id="jd-text"
                rows={4}
                placeholder="Paste the full job requirements, tech stack, and responsibilities..."
                {...form.register('jobDescriptionText')}
              />
              {form.formState.errors.jobDescriptionText && (
                <p className="text-xs text-destructive">{form.formState.errors.jobDescriptionText.message}</p>
              )}
            </div>

            <Button type="submit" disabled={matchMutation.isPending}>
              {matchMutation.isPending ? 'Matching Against JD...' : 'Match Job Description'}
            </Button>
          </form>
        </CardContent>
      </Card>

      {activeMatch && (
        <div className="space-y-4">
          <Card>
            <CardHeader className="pb-2">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <CardDescription>
                    {activeMatch.companyName || 'Target Role'} &middot; {activeMatch.targetRole || 'JD Alignment'}
                  </CardDescription>
                  <CardTitle className="font-mono text-2xl">{activeMatch.matchPercentage}% Match</CardTitle>
                </div>
                <Badge variant="outline" className="font-mono">
                  Overall: {activeMatch.overallScore}/100
                </Badge>
              </div>
            </CardHeader>
            <CardContent>
              <ProgressBar value={activeMatch.matchPercentage} label="JD Match Score" />
            </CardContent>
          </Card>

          <div className="grid gap-4 md:grid-cols-2">
            <Card>
              <CardHeader className="pb-2">
                <CardTitle className="flex items-center gap-1.5 text-sm text-emerald-700 dark:text-emerald-400">
                  <CheckCircle2 className="h-4 w-4" />
                  Matched Skills
                </CardTitle>
              </CardHeader>
              <CardContent className="flex flex-wrap gap-1.5">
                {activeMatch.matchedSkills.length === 0 ? (
                  <p className="text-xs text-muted-foreground">None highlighted.</p>
                ) : (
                  activeMatch.matchedSkills.map((sk, idx) => (
                    <Badge key={idx} variant="success" className="text-xs">
                      {sk}
                    </Badge>
                  ))
                )}
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="pb-2">
                <CardTitle className="flex items-center gap-1.5 text-sm text-amber-700 dark:text-amber-400">
                  <XCircle className="h-4 w-4" />
                  Missing Skills / Gaps
                </CardTitle>
              </CardHeader>
              <CardContent className="flex flex-wrap gap-1.5">
                {activeMatch.missingSkills.length === 0 ? (
                  <p className="text-xs text-muted-foreground">Zero critical missing skills detected.</p>
                ) : (
                  activeMatch.missingSkills.map((sk, idx) => {
                    const matchedTopic = activeMatch.gapTopicMatches?.find(
                      (gm) => gm.skillGap.toLowerCase() === sk.toLowerCase()
                    );
                    return (
                      <div key={idx} className="inline-flex items-center gap-1 rounded-full border bg-amber-500/5 pr-1">
                        <Badge variant="warning" className="text-xs">
                          {sk}
                        </Badge>
                        {matchedTopic && (
                          <Link
                            to={`/app/roadmap/topics/${matchedTopic.topicId}`}
                            className="inline-flex items-center gap-0.5 px-1.5 py-0.5 text-[11px] font-medium text-primary hover:underline"
                          >
                            Study in Roadmap
                            <ArrowRight className="h-3 w-3" />
                          </Link>
                        )}
                      </div>
                    );
                  })
                )}
              </CardContent>
            </Card>
          </div>

          {activeMatch.recommendedTopics.length > 0 && (
            <Card className="border-primary/20">
              <CardHeader className="pb-2">
                <CardTitle className="flex items-center gap-2 text-sm">
                  <BookOpen className="h-4 w-4 text-primary" />
                  Recommended Syllabus Modules to Study
                </CardTitle>
              </CardHeader>
              <CardContent className="grid gap-2 sm:grid-cols-2">
                {activeMatch.recommendedTopics.map((topic) => (
                  <Link
                    key={topic.topicId}
                    to={`/app/roadmap/topics/${topic.topicId}`}
                    className="flex items-center justify-between rounded-md border p-2.5 text-xs transition-colors hover:border-primary hover:bg-primary/5"
                  >
                    <div>
                      <p className="font-semibold text-foreground">{topic.title}</p>
                      <p className="text-[11px] text-muted-foreground">{topic.domainName}</p>
                    </div>
                    <ArrowRight className="h-4 w-4 text-primary" />
                  </Link>
                ))}
              </CardContent>
            </Card>
          )}

          {activeMatch.actionPlan.length > 0 && (
            <Card>
              <CardHeader className="pb-2">
                <CardTitle className="text-sm">Tailored Bullets &amp; Action Plan</CardTitle>
              </CardHeader>
              <CardContent className="space-y-3 text-xs">
                {activeMatch.tailoredBullets.map((tb, idx) => (
                  <div key={idx} className="rounded border p-2.5">
                    <Badge variant="outline" className="mb-1 text-[10px]">
                      {tb.targetSection}
                    </Badge>
                    <p>{tb.suggestion}</p>
                  </div>
                ))}
                <ul className="list-disc space-y-1 pl-4 text-muted-foreground">
                  {activeMatch.actionPlan.map((step, idx) => (
                    <li key={idx}>{step}</li>
                  ))}
                </ul>
              </CardContent>
            </Card>
          )}
        </div>
      )}
    </div>
  );
}
