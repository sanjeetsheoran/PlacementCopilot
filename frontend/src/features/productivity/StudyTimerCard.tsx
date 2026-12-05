import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Clock, Play, PlusCircle, Square, Timer, X } from 'lucide-react';
import { productivityApi } from '@/features/productivity/productivityApi';
import {
  manualSessionSchema,
  type ManualSessionFormValues,
} from '@/features/productivity/productivitySchemas';
import type { TopicOption } from '@/features/productivity/DailyGoalsPanel';
import { ApiClientError } from '@/lib/apiClient';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Select, Textarea } from '@/components/ui/form-controls';

function formatElapsedHms(startedAtIso: string, nowMs: number): string {
  const startMs = Date.parse(startedAtIso);
  if (Number.isNaN(startMs)) return '00:00:00';
  const totalSec = Math.max(0, Math.floor((nowMs - startMs) / 1000));
  const hrs = Math.floor(totalSec / 3600);
  const mins = Math.floor((totalSec % 3600) / 60);
  const secs = totalSec % 60;
  return [hrs, mins, secs].map((v) => String(v).padStart(2, '0')).join(':');
}

export function StudyTimerCard({ topicOptions = [] }: { topicOptions?: TopicOption[] }) {
  const queryClient = useQueryClient();
  const [selectedTopicId, setSelectedTopicId] = useState('');
  const [timerNotes, setTimerNotes] = useState('');
  const [nowMs, setNowMs] = useState(() => Date.now());
  const [manualModalOpen, setManualModalOpen] = useState(false);
  const [manualErrorMsg, setManualErrorMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [feedbackMsg, setFeedbackMsg] = useState<string | null>(null);

  const activeTimerQuery = useQuery({
    queryKey: ['productivity', 'timer', 'active'],
    queryFn: productivityApi.getActiveTimer,
  });

  const sessionsQuery = useQuery({
    queryKey: ['productivity', 'sessions'],
    queryFn: () => productivityApi.listSessions({ page: 0, size: 6 }),
  });

  const activeSession = activeTimerQuery.data ?? null;

  useEffect(() => {
    if (!activeSession) return;
    setNowMs(Date.now());
    const id = window.setInterval(() => {
      setNowMs(Date.now());
    }, 1000);
    return () => window.clearInterval(id);
  }, [activeSession]);

  const invalidateAll = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['productivity', 'timer', 'active'] }),
      queryClient.invalidateQueries({ queryKey: ['productivity', 'sessions'] }),
      queryClient.invalidateQueries({ queryKey: ['productivity', 'streak'] }),
      queryClient.invalidateQueries({ queryKey: ['productivity', 'heatmap'] }),
      queryClient.invalidateQueries({ queryKey: ['productivity', 'weekly-summary'] }),
    ]);
  };

  const startMutation = useMutation({
    mutationFn: () => {
      const topicMatch = topicOptions.find((t) => t.topicId === selectedTopicId);
      return productivityApi.startTimer({
        domainId: topicMatch?.domainId,
        topicId: topicMatch?.topicId,
        notes: timerNotes.trim() || undefined,
      });
    },
    onSuccess: async () => {
      setErrorMsg(null);
      setFeedbackMsg('Study timer started.');
      await invalidateAll();
    },
    onError: (err) => {
      setFeedbackMsg(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Could not start study timer.');
    },
  });

  const stopMutation = useMutation({
    mutationFn: () =>
      productivityApi.stopActiveTimer({
        notes: timerNotes.trim() || undefined,
      }),
    onSuccess: async (stopped) => {
      setErrorMsg(null);
      setFeedbackMsg(`Session saved (${stopped.durationMinutes} min recorded).`);
      setTimerNotes('');
      await invalidateAll();
    },
    onError: (err) => {
      setFeedbackMsg(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Could not stop timer.');
    },
  });

  const {
    register,
    handleSubmit,
    reset: resetManualForm,
    formState: { errors },
  } = useForm<ManualSessionFormValues>({
    resolver: zodResolver(manualSessionSchema),
    defaultValues: { durationMinutes: 45, sessionDate: '', topicId: '', notes: '' },
  });

  const manualMutation = useMutation({
    mutationFn: (values: ManualSessionFormValues) => {
      const topicMatch = topicOptions.find((t) => t.topicId === values.topicId);
      return productivityApi.logManualSession({
        durationMinutes: values.durationMinutes,
        sessionDate: values.sessionDate ? values.sessionDate : undefined,
        domainId: topicMatch?.domainId,
        topicId: topicMatch?.topicId,
        notes: values.notes?.trim() || undefined,
      });
    },
    onSuccess: async (saved) => {
      setErrorMsg(null);
      setManualErrorMsg(null);
      setFeedbackMsg(`Logged ${saved.durationMinutes} min manual study session.`);
      setManualModalOpen(false);
      resetManualForm();
      await invalidateAll();
    },
    onError: (err) => {
      setFeedbackMsg(null);
      setManualErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to log manual session.');
    },
  });

  return (
    <>
      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div>
              <CardTitle className="flex items-center gap-2 text-lg">
                <Timer className="h-5 w-5 text-primary" />
                Live Study Timer
              </CardTitle>
              <CardDescription>
                Server-synced stopwatch that persists across refreshes.
              </CardDescription>
            </div>
            <Button
              type="button"
              size="sm"
              variant="outline"
              onClick={() => setManualModalOpen(true)}
            >
              <PlusCircle className="h-3.5 w-3.5" />
              Log Manual Session
            </Button>
          </div>
        </CardHeader>

        <CardContent className="space-y-4">
          {feedbackMsg && <Alert variant="success">{feedbackMsg}</Alert>}
          {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

          {/* Clock Display */}
          <div className="flex flex-col items-center justify-between gap-4 rounded-lg border bg-muted/30 p-5 sm:flex-row">
            <div>
              <p className="text-xs font-medium uppercase tracking-wider text-muted-foreground">
                {activeSession ? 'Active Session Elapsed' : 'Ready to Study'}
              </p>
              <p
                className="mt-1 font-mono text-3xl font-bold tracking-tight"
                data-testid="study-timer-clock"
              >
                {activeSession ? formatElapsedHms(activeSession.startedAt, nowMs) : '00:00:00'}
              </p>
              {activeSession?.topicTitle && (
                <p className="mt-1 text-xs text-muted-foreground">
                  Focusing on: <span className="font-medium text-foreground">{activeSession.topicTitle}</span>
                </p>
              )}
            </div>

            <div className="flex gap-2">
              {!activeSession ? (
                <Button
                  type="button"
                  disabled={startMutation.isPending || activeTimerQuery.isLoading}
                  onClick={() => startMutation.mutate()}
                >
                  <Play className="h-4 w-4" />
                  {startMutation.isPending ? 'Starting...' : 'Start Timer'}
                </Button>
              ) : (
                <Button
                  type="button"
                  variant="destructive"
                  disabled={stopMutation.isPending}
                  onClick={() => stopMutation.mutate()}
                >
                  <Square className="h-4 w-4" />
                  {stopMutation.isPending ? 'Stopping...' : 'Stop & Save'}
                </Button>
              )}
            </div>
          </div>

          {/* Topic & Notes */}
          <div className="grid gap-3 sm:grid-cols-2">
            {!activeSession && (
              <div className="space-y-1">
                <Label htmlFor="timer-topic">Topic (Optional)</Label>
                <Select
                  id="timer-topic"
                  value={selectedTopicId}
                  onChange={(e) => setSelectedTopicId(e.target.value)}
                >
                  <option value="">General study session</option>
                  {topicOptions.map((t) => (
                    <option key={t.topicId} value={t.topicId}>
                      {t.title} ({t.domainName})
                    </option>
                  ))}
                </Select>
              </div>
            )}
            <div className={activeSession ? 'sm:col-span-2 space-y-1' : 'space-y-1'}>
              <Label htmlFor="timer-notes">Session Notes (Optional)</Label>
              <Input
                id="timer-notes"
                placeholder="What are you working on?"
                value={timerNotes}
                onChange={(e) => setTimerNotes(e.target.value)}
              />
            </div>
          </div>

          {/* Recent Sessions */}
          <div className="space-y-2 border-t pt-4">
            <h3 className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
              Recent Study Sessions
            </h3>
            {sessionsQuery.isLoading ? (
              <p className="text-xs text-muted-foreground">Loading sessions...</p>
            ) : !sessionsQuery.data || sessionsQuery.data.content.length === 0 ? (
              <p className="text-xs text-muted-foreground">
                No study sessions recorded yet. Start the timer or log a manual session.
              </p>
            ) : (
              <div className="divide-y rounded-lg border">
                {sessionsQuery.data.content.map((s) => (
                  <div key={s.id} className="flex flex-wrap items-center justify-between gap-2 p-2.5 text-xs">
                    <div className="space-y-0.5">
                      <div className="flex flex-wrap items-center gap-1.5">
                        <Badge variant={s.status === 'ACTIVE' ? 'warning' : 'secondary'}>
                          {s.mode}
                        </Badge>
                        <span className="font-medium">{s.topicTitle || 'General Study'}</span>
                        <span className="text-muted-foreground">· {s.sessionDate}</span>
                      </div>
                      {s.notes && <p className="text-muted-foreground">{s.notes}</p>}
                    </div>
                    <span className="flex items-center gap-1 font-mono font-medium">
                      <Clock className="h-3 w-3 text-muted-foreground" />
                      {s.status === 'ACTIVE' ? 'Running' : `${s.durationMinutes} min`}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>
        </CardContent>
      </Card>

      {/* Manual Study Session Modal */}
      {manualModalOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="manual-session-title"
        >
          <Card className="w-full max-w-md shadow-xl">
            <CardHeader className="flex flex-row items-center justify-between pb-3">
              <div>
                <CardTitle id="manual-session-title" className="text-base">
                  Log Manual Study Session
                </CardTitle>
                <CardDescription>Record offline study or practice time (1–1440 min).</CardDescription>
              </div>
              <Button
                type="button"
                variant="ghost"
                size="icon"
                aria-label="Close modal"
                onClick={() => setManualModalOpen(false)}
              >
                <X className="h-4 w-4" />
              </Button>
            </CardHeader>
            <CardContent>
              <form
                onSubmit={handleSubmit((values) => manualMutation.mutate(values))}
                className="space-y-4"
              >
                {manualErrorMsg && <Alert variant="destructive">{manualErrorMsg}</Alert>}
                <div className="grid grid-cols-2 gap-3">
                  <div className="space-y-1">
                    <Label htmlFor="manual-duration">Duration (Minutes)</Label>
                    <Input
                      id="manual-duration"
                      type="number"
                      min="1"
                      max="1440"
                      {...register('durationMinutes')}
                    />
                    {errors.durationMinutes && (
                      <p className="text-xs text-destructive">{errors.durationMinutes.message}</p>
                    )}
                  </div>
                  <div className="space-y-1">
                    <Label htmlFor="manual-date">Date (Optional)</Label>
                    <Input id="manual-date" type="date" {...register('sessionDate')} />
                  </div>
                </div>

                <div className="space-y-1">
                  <Label htmlFor="manual-topic">Roadmap Topic (Optional)</Label>
                  <Select id="manual-topic" {...register('topicId')}>
                    <option value="">General study</option>
                    {topicOptions.map((t) => (
                      <option key={t.topicId} value={t.topicId}>
                        {t.title} ({t.domainName})
                      </option>
                    ))}
                  </Select>
                </div>

                <div className="space-y-1">
                  <Label htmlFor="manual-notes">Notes</Label>
                  <Textarea
                    id="manual-notes"
                    rows={3}
                    placeholder="Key topics covered or problems solved..."
                    {...register('notes')}
                  />
                  {errors.notes && (
                    <p className="text-xs text-destructive">{errors.notes.message}</p>
                  )}
                </div>

                <div className="flex justify-end gap-2">
                  <Button
                    type="button"
                    variant="outline"
                    onClick={() => setManualModalOpen(false)}
                  >
                    Cancel
                  </Button>
                  <Button type="submit" disabled={manualMutation.isPending}>
                    {manualMutation.isPending ? 'Saving...' : 'Save Session'}
                  </Button>
                </div>
              </form>
            </CardContent>
          </Card>
        </div>
      )}
    </>
  );
}
