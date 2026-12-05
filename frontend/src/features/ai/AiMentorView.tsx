import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { Compass, Flame, Lightbulb, Sparkles, Target } from 'lucide-react';
import { aiApi } from '@/features/ai/aiApi';
import { ApiClientError } from '@/lib/apiClient';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import type { AiMentorBriefingDto } from '@/types/api';

export function AiMentorView() {
  const queryClient = useQueryClient();
  const [focusArea, setFocusArea] = useState('');
  const [briefing, setBriefing] = useState<AiMentorBriefingDto | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const mentorMutation = useMutation({
    mutationFn: () =>
      aiApi.generateMentorBriefing(focusArea.trim() ? { focusArea: focusArea.trim() } : {}),
    onSuccess: async (data) => {
      setErrorMsg(null);
      setBriefing(data);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['ai', 'sessions'] }),
        queryClient.invalidateQueries({ queryKey: ['ai', 'quota'] }),
      ]);
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to generate AI Mentor briefing');
    },
  });

  return (
    <div className="space-y-6">
      {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-base">
            <Compass className="h-4 w-4 text-primary" />
            Personalized AI Mentor Briefing
          </CardTitle>
          <CardDescription className="text-xs">
            Synthesizes your real curriculum readiness, unlocked topics, study streak, and evaluation history.
          </CardDescription>
        </CardHeader>
        <CardContent className="flex flex-wrap gap-2">
          <Input
            className="flex-1 min-w-[220px]"
            placeholder="Optional focus area (e.g., Java Concurrency, System Design)..."
            aria-label="Mentor focus area"
            value={focusArea}
            onChange={(e) => setFocusArea(e.target.value)}
          />
          <Button type="button" onClick={() => mentorMutation.mutate()} disabled={mentorMutation.isPending}>
            <Sparkles className="h-4 w-4" />
            {mentorMutation.isPending ? 'Analyzing Telemetry...' : 'Generate Mentor Briefing'}
          </Button>
        </CardContent>
      </Card>

      {briefing && (
        <div className="space-y-4">
          <Card className="border-primary/20">
            <CardHeader className="pb-2">
              <div className="flex items-center justify-between">
                <CardTitle className="text-base">Executive Briefing</CardTitle>
                <span className="text-xs text-muted-foreground">
                  {new Date(briefing.generatedAt).toLocaleString()}
                </span>
              </div>
            </CardHeader>
            <CardContent className="space-y-3">
              <p className="text-sm leading-relaxed">{briefing.summary}</p>
              <div className="flex items-start gap-2 rounded-md border bg-amber-500/5 p-3 text-xs">
                <Flame className="mt-0.5 h-4 w-4 shrink-0 text-amber-500" />
                <div>
                  <p className="font-semibold">Streak &amp; Consistency Advice</p>
                  <p className="text-muted-foreground">{briefing.streakAdvice}</p>
                </div>
              </div>
            </CardContent>
          </Card>

          <div className="grid gap-4 md:grid-cols-2">
            <Card>
              <CardHeader className="pb-2">
                <CardTitle className="flex items-center gap-2 text-sm">
                  <Target className="h-4 w-4 text-primary" />
                  Priority Next Actions
                </CardTitle>
              </CardHeader>
              <CardContent className="space-y-2.5">
                {briefing.priorityActions.map((act, idx) => (
                  <div key={idx} className="rounded border p-2.5 text-xs">
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-semibold">{act.title}</span>
                      <Badge variant="outline" className="text-[10px]">
                        {act.actionType}
                      </Badge>
                    </div>
                    <p className="mt-1 text-muted-foreground">{act.reason}</p>
                  </div>
                ))}
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="pb-2">
                <CardTitle className="flex items-center gap-2 text-sm">
                  <Lightbulb className="h-4 w-4 text-primary" />
                  Weak Topics &amp; Interview Tips
                </CardTitle>
              </CardHeader>
              <CardContent className="space-y-3 text-xs">
                {briefing.weakTopics.length > 0 && (
                  <div className="space-y-1.5">
                    <p className="font-semibold text-muted-foreground uppercase tracking-wide text-[11px]">
                      Focus Topics
                    </p>
                    {briefing.weakTopics.map((wt, idx) => (
                      <div key={idx} className="rounded border p-2">
                        <p className="font-medium">{wt.topicTitle}</p>
                        <p className="text-muted-foreground">{wt.observation}</p>
                      </div>
                    ))}
                  </div>
                )}

                <div className="space-y-1">
                  <p className="font-semibold text-muted-foreground uppercase tracking-wide text-[11px]">
                    Interview Readiness Tips
                  </p>
                  <ul className="list-disc space-y-1 pl-4 text-muted-foreground">
                    {briefing.interviewReadinessTips.map((tip, idx) => (
                      <li key={idx}>{tip}</li>
                    ))}
                  </ul>
                </div>
              </CardContent>
            </Card>
          </div>
        </div>
      )}
    </div>
  );
}
