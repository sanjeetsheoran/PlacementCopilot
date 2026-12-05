import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { AlertTriangle, ArrowRight, BookOpen, CheckCircle2, Sparkles, Wand2 } from 'lucide-react';
import { resumeApi } from '@/features/resume/resumeApi';
import { ApiClientError } from '@/lib/apiClient';
import { ProgressBar } from '@/components/shared/ProgressBar';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import type { ResumeAnalysisDto } from '@/types/api';

export function AtsAnalyzerView({
  resumeId,
  resumeName,
  savedAnalyses,
  selectedAnalysisId,
}: {
  resumeId: string;
  resumeName: string;
  savedAnalyses: ResumeAnalysisDto[];
  selectedAnalysisId?: string | null;
}) {
  const queryClient = useQueryClient();
  const [targetRole, setTargetRole] = useState('');
  const [latestResult, setLatestResult] = useState<ResumeAnalysisDto | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const analyzeMutation = useMutation({
    mutationFn: () =>
      resumeApi.analyzeResume(resumeId, targetRole.trim() ? { targetRole: targetRole.trim() } : {}),
    onSuccess: async (data) => {
      setErrorMsg(null);
      setLatestResult(data);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['resumes', 'detail', resumeId] }),
        queryClient.invalidateQueries({ queryKey: ['resumes', 'analyses'] }),
      ]);
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to run ATS Resume Analysis');
    },
  });

  const selectedFromHistory = selectedAnalysisId
    ? savedAnalyses.find((a) => a.id === selectedAnalysisId) ?? null
    : null;
  const activeReport =
    selectedFromHistory ??
    (latestResult && latestResult.resumeId === resumeId ? latestResult : savedAnalyses[0] ?? null);

  return (
    <div className="space-y-4">
      {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="flex items-center gap-2 text-base">
            <Sparkles className="h-4 w-4 text-primary" />
            ATS Resume Analyzer &mdash; {resumeName}
          </CardTitle>
          <CardDescription className="text-xs">
            Score ATS compatibility, inspect section weaknesses, and review concrete bullet rewrites.
          </CardDescription>
        </CardHeader>
        <CardContent className="flex flex-wrap gap-2">
          <Input
            className="flex-1 min-w-[200px]"
            placeholder="Optional target role (e.g., Java Backend Engineer)"
            aria-label="ATS Target Role"
            value={targetRole}
            onChange={(e) => setTargetRole(e.target.value)}
          />
          <Button type="button" onClick={() => analyzeMutation.mutate()} disabled={analyzeMutation.isPending}>
            <Wand2 className="h-4 w-4" />
            {analyzeMutation.isPending ? 'Analyzing Resume...' : 'Run ATS Analysis'}
          </Button>
        </CardContent>
      </Card>

      {activeReport && (
        <div className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2">
            <Card>
              <CardHeader className="pb-2">
                <CardDescription>ATS Parsability Score</CardDescription>
                <CardTitle className="font-mono text-2xl">{activeReport.atsScore} / 100</CardTitle>
              </CardHeader>
              <CardContent>
                <ProgressBar value={activeReport.atsScore} label="ATS Score" />
              </CardContent>
            </Card>
            <Card>
              <CardHeader className="pb-2">
                <CardDescription>Overall Resume Quality</CardDescription>
                <CardTitle className="font-mono text-2xl">{activeReport.overallScore} / 100</CardTitle>
              </CardHeader>
              <CardContent>
                <ProgressBar value={activeReport.overallScore} label="Overall Score" />
              </CardContent>
            </Card>
          </div>

          {activeReport.sectionFeedback.length > 0 && (
            <Card>
              <CardHeader className="pb-2">
                <CardTitle className="text-sm">Section-by-Section Breakdown</CardTitle>
              </CardHeader>
              <CardContent className="grid gap-3 sm:grid-cols-2">
                {activeReport.sectionFeedback.map((sf, idx) => (
                  <div key={idx} className="space-y-1.5 rounded border p-3 text-xs">
                    <div className="flex items-center justify-between">
                      <span className="font-semibold">{sf.section}</span>
                      <span className="font-mono font-semibold">{sf.score}/100</span>
                    </div>
                    <ProgressBar value={sf.score} label={sf.section} />
                    <p className="text-muted-foreground">{sf.feedback}</p>
                  </div>
                ))}
              </CardContent>
            </Card>
          )}

          <div className="grid gap-4 md:grid-cols-2">
            <Card>
              <CardHeader className="pb-2">
                <CardTitle className="flex items-center gap-1.5 text-sm text-emerald-700 dark:text-emerald-400">
                  <CheckCircle2 className="h-4 w-4" />
                  Key Strengths
                </CardTitle>
              </CardHeader>
              <CardContent>
                <ul className="list-disc space-y-1 pl-4 text-xs">
                  {activeReport.strengths.map((s, idx) => (
                    <li key={idx}>{s}</li>
                  ))}
                </ul>
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="pb-2">
                <CardTitle className="flex items-center gap-1.5 text-sm text-amber-700 dark:text-amber-400">
                  <AlertTriangle className="h-4 w-4" />
                  Improvements &amp; Keywords
                </CardTitle>
              </CardHeader>
              <CardContent className="space-y-2.5 text-xs">
                <ul className="list-disc space-y-1 pl-4">
                  {activeReport.weaknesses.map((w, idx) => (
                    <li key={idx}>{w}</li>
                  ))}
                </ul>
                {activeReport.recommendedKeywords.length > 0 && (
                  <div className="flex flex-wrap gap-1 pt-1">
                    {activeReport.recommendedKeywords.map((kw, idx) => (
                      <Badge key={idx} variant="secondary" className="text-[11px]">
                        + {kw}
                      </Badge>
                    ))}
                  </div>
                )}
              </CardContent>
            </Card>
          </div>

          {activeReport.recommendedTopics && activeReport.recommendedTopics.length > 0 && (
            <Card className="border-primary/20" data-testid="ats-recommended-topics">
              <CardHeader className="pb-2">
                <CardTitle className="flex items-center gap-2 text-sm">
                  <BookOpen className="h-4 w-4 text-primary" />
                  Study Recommended Roadmap Topics
                </CardTitle>
              </CardHeader>
              <CardContent className="grid gap-2 sm:grid-cols-2">
                {activeReport.recommendedTopics.map((topic) => (
                  <Link
                    key={topic.topicId}
                    to={`/app/roadmap/topics/${topic.topicId}`}
                    className="flex items-center justify-between rounded-md border p-2.5 text-xs transition-colors hover:border-primary hover:bg-primary/5"
                  >
                    <div>
                      <p className="font-semibold text-foreground">{topic.title}</p>
                      <p className="text-[11px] text-muted-foreground">{topic.domainName}</p>
                    </div>
                    <span className="inline-flex items-center gap-1 font-medium text-primary">
                      Study in Roadmap
                      <ArrowRight className="h-3.5 w-3.5" />
                    </span>
                  </Link>
                ))}
              </CardContent>
            </Card>
          )}

          {activeReport.bulletImprovements.length > 0 && (
            <Card>
              <CardHeader className="pb-2">
                <CardTitle className="text-sm">Suggested Bullet Rewrites</CardTitle>
              </CardHeader>
              <CardContent className="space-y-3 text-xs">
                {activeReport.bulletImprovements.map((b, idx) => (
                  <div key={idx} className="space-y-1 rounded border p-3">
                    <p className="text-muted-foreground line-through">{b.original}</p>
                    <p className="font-medium text-emerald-700 dark:text-emerald-400">{b.improved}</p>
                    <p className="text-[11px] text-muted-foreground">Why: {b.reason}</p>
                  </div>
                ))}
              </CardContent>
            </Card>
          )}
        </div>
      )}
    </div>
  );
}
