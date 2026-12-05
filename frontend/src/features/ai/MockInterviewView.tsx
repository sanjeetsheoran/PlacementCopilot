import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Award, CheckCircle2, HelpCircle, Play, Send } from 'lucide-react';
import { aiApi } from '@/features/ai/aiApi';
import {
  answerSubmissionSchema,
  mockInterviewSetupSchema,
  type AnswerSubmissionValues,
  type MockInterviewSetupValues,
} from '@/features/ai/aiSchemas';
import { AiEvaluationCard } from '@/features/ai/AiEvaluationCard';
import type { TopicOption } from '@/features/productivity/DailyGoalsPanel';
import { ApiClientError } from '@/lib/apiClient';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Select, Textarea } from '@/components/ui/form-controls';
import { ProgressBar } from '@/components/shared/ProgressBar';
import type { AiEvaluationDto, InterviewTurnHistoryItem, MockInterviewTurnDto } from '@/types/api';

interface ActiveInterviewState {
  sessionId: string;
  title: string;
  difficulty: string;
  targetRole: string;
  currentQuestionNumber: number;
  totalQuestions: number;
  question: string;
  expectedFocusAreas: string[];
  hints: string[];
}

export function MockInterviewView({
  domainOptions,
  topicOptions,
}: {
  domainOptions: { id: string; name: string }[];
  topicOptions: TopicOption[];
}) {
  const queryClient = useQueryClient();
  const [activeInterview, setActiveInterview] = useState<ActiveInterviewState | null>(null);
  const [turnHistory, setTurnHistory] = useState<InterviewTurnHistoryItem[]>([]);
  const [lastTurn, setLastTurn] = useState<MockInterviewTurnDto | null>(null);
  const [showHints, setShowHints] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  // Standalone Quick Evaluator state
  const [standaloneQuestion, setStandaloneQuestion] = useState('');
  const [standaloneAnswer, setStandaloneAnswer] = useState('');
  const [standaloneResult, setStandaloneResult] = useState<AiEvaluationDto | null>(null);
  const [standaloneError, setStandaloneError] = useState<string | null>(null);

  const evaluationsQuery = useQuery({
    queryKey: ['ai', 'evaluations'],
    queryFn: () => aiApi.listEvaluations({ page: 0, size: 5 }),
  });

  const setupForm = useForm<MockInterviewSetupValues>({
    resolver: zodResolver(mockInterviewSetupSchema),
    defaultValues: {
      domainId: domainOptions[0]?.id ?? '',
      topicId: '',
      difficulty: 'INTERMEDIATE',
      targetRole: 'Software Engineer',
      questionCount: 3,
    },
  });

  const answerForm = useForm<AnswerSubmissionValues>({
    resolver: zodResolver(answerSubmissionSchema),
    defaultValues: { userAnswer: '' },
  });

  const startMutation = useMutation({
    mutationFn: (vals: MockInterviewSetupValues) =>
      aiApi.startMockInterview({
        domainId: vals.domainId,
        topicId: vals.topicId || undefined,
        difficulty: vals.difficulty,
        targetRole: vals.targetRole?.trim() || undefined,
        questionCount: vals.questionCount,
      }),
    onSuccess: async (data) => {
      setErrorMsg(null);
      setLastTurn(null);
      setTurnHistory([]);
      setShowHints(false);
      answerForm.reset({ userAnswer: '' });
      setActiveInterview({
        sessionId: data.session.id,
        title: data.session.title,
        difficulty: data.difficulty,
        targetRole: data.targetRole,
        currentQuestionNumber: data.currentQuestionNumber,
        totalQuestions: data.totalQuestions,
        question: data.question,
        expectedFocusAreas: data.expectedFocusAreas,
        hints: data.hintsAvailable,
      });
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['ai', 'sessions'] }),
        queryClient.invalidateQueries({ queryKey: ['ai', 'quota'] }),
      ]);
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to start mock interview');
    },
  });

  const submitAnswerMutation = useMutation({
    mutationFn: (vals: AnswerSubmissionValues) =>
      aiApi.submitInterviewAnswer(activeInterview!.sessionId, {
        questionText: activeInterview!.question,
        userAnswer: vals.userAnswer,
        previousTurns: turnHistory.length > 0 ? turnHistory : undefined,
      }),
    onSuccess: async (turn, submittedVals) => {
      setErrorMsg(null);
      setLastTurn(turn);
      setShowHints(false);
      if (activeInterview) {
        setTurnHistory((prev) => [
          ...prev,
          { question: activeInterview.question, answer: submittedVals.userAnswer.trim() },
        ]);
      }
      answerForm.reset({ userAnswer: '' });
      if (turn.sessionCompleted) {
        setActiveInterview(null);
      } else if (turn.nextQuestion && activeInterview) {
        setActiveInterview({
          ...activeInterview,
          currentQuestionNumber: turn.currentQuestionNumber,
          question: turn.nextQuestion,
          expectedFocusAreas: turn.nextExpectedFocusAreas,
          hints: turn.nextHints,
        });
      }
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['ai', 'evaluations'] }),
        queryClient.invalidateQueries({ queryKey: ['ai', 'quota'] }),
      ]);
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to evaluate answer');
    },
  });

  const standaloneMutation = useMutation({
    mutationFn: () =>
      aiApi.evaluateAnswer({
        questionText: standaloneQuestion.trim(),
        userAnswer: standaloneAnswer.trim(),
        difficulty: 'INTERMEDIATE',
      }),
    onSuccess: async (evalDto) => {
      setStandaloneError(null);
      setStandaloneResult(evalDto);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['ai', 'evaluations'] }),
        queryClient.invalidateQueries({ queryKey: ['ai', 'quota'] }),
      ]);
    },
    onError: (err) => {
      setStandaloneError(err instanceof ApiClientError ? err.message : 'Evaluation failed');
    },
  });

  return (
    <div className="space-y-6">
      {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

      {/* Interview Setup or Active Question Runner */}
      {!activeInterview ? (
        <Card>
          <CardHeader>
            <CardTitle className="text-base">Start Adaptive Mock Interview</CardTitle>
            <CardDescription className="text-xs">
              Answer adaptive technical questions with real-time 4-axis rubric evaluation.
            </CardDescription>
          </CardHeader>
          <CardContent>
            <form
              onSubmit={setupForm.handleSubmit((vals) => startMutation.mutate(vals))}
              className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5"
            >
              <div className="space-y-1">
                <Label htmlFor="interview-domain">Domain</Label>
                <Select id="interview-domain" {...setupForm.register('domainId')}>
                  <option value="">Select Domain</option>
                  {domainOptions.map((d) => (
                    <option key={d.id} value={d.id}>
                      {d.name}
                    </option>
                  ))}
                </Select>
                {setupForm.formState.errors.domainId && (
                  <p className="text-xs text-destructive">{setupForm.formState.errors.domainId.message}</p>
                )}
              </div>

              <div className="space-y-1">
                <Label htmlFor="interview-topic">Topic (Optional)</Label>
                <Select id="interview-topic" {...setupForm.register('topicId')}>
                  <option value="">Entire Track</option>
                  {topicOptions.map((t) => (
                    <option key={t.topicId} value={t.topicId}>
                      {t.title}
                    </option>
                  ))}
                </Select>
              </div>

              <div className="space-y-1">
                <Label htmlFor="interview-difficulty">Difficulty</Label>
                <Select id="interview-difficulty" {...setupForm.register('difficulty')}>
                  <option value="BEGINNER">Beginner</option>
                  <option value="INTERMEDIATE">Intermediate</option>
                  <option value="ADVANCED">Advanced</option>
                </Select>
              </div>

              <div className="space-y-1">
                <Label htmlFor="interview-role">Target Role</Label>
                <Input id="interview-role" placeholder="Software Engineer" {...setupForm.register('targetRole')} />
              </div>

              <div className="space-y-1">
                <Label htmlFor="interview-count">Questions (3–10)</Label>
                <div className="flex gap-2">
                  <Input id="interview-count" type="number" min={3} max={10} {...setupForm.register('questionCount')} />
                  <Button type="submit" disabled={startMutation.isPending}>
                    <Play className="h-4 w-4" />
                    {startMutation.isPending ? 'Starting...' : 'Start'}
                  </Button>
                </div>
              </div>
            </form>
          </CardContent>
        </Card>
      ) : (
        <Card className="border-primary/30">
          <CardHeader className="pb-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <CardTitle className="text-base">{activeInterview.title}</CardTitle>
                <CardDescription className="text-xs">
                  {activeInterview.targetRole} &middot; {activeInterview.difficulty}
                </CardDescription>
              </div>
              <Badge variant="default">
                Question {activeInterview.currentQuestionNumber} of {activeInterview.totalQuestions}
              </Badge>
            </div>
          </CardHeader>

          <CardContent className="space-y-4">
            <div className="rounded-md border bg-muted/30 p-4">
              <p className="text-sm font-semibold text-foreground">{activeInterview.question}</p>
              {activeInterview.expectedFocusAreas.length > 0 && (
                <div className="mt-2.5 flex flex-wrap gap-1.5">
                  {activeInterview.expectedFocusAreas.map((area, idx) => (
                    <Badge key={idx} variant="outline" className="text-[11px]">
                      Focus: {area}
                    </Badge>
                  ))}
                </div>
              )}
              {activeInterview.hints.length > 0 && (
                <div className="mt-2.5">
                  <Button type="button" variant="ghost" size="sm" onClick={() => setShowHints((v) => !v)}>
                    <HelpCircle className="h-3.5 w-3.5" />
                    {showHints ? 'Hide Hints' : 'Show Hints'}
                  </Button>
                  {showHints && (
                    <ul className="mt-1.5 list-disc space-y-0.5 pl-5 text-xs text-muted-foreground">
                      {activeInterview.hints.map((h, idx) => (
                        <li key={idx}>{h}</li>
                      ))}
                    </ul>
                  )}
                </div>
              )}
            </div>

            <form
              onSubmit={answerForm.handleSubmit((vals) => submitAnswerMutation.mutate(vals))}
              className="space-y-2"
            >
              <Label htmlFor="interview-answer">Your Interview Answer</Label>
              <Textarea
                id="interview-answer"
                rows={4}
                placeholder="Explain your approach, complexity, edge cases, and trade-offs..."
                {...answerForm.register('userAnswer')}
              />
              {answerForm.formState.errors.userAnswer && (
                <p className="text-xs text-destructive">{answerForm.formState.errors.userAnswer.message}</p>
              )}
              <div className="flex justify-end">
                <Button type="submit" disabled={submitAnswerMutation.isPending}>
                  <Send className="h-4 w-4" />
                  {submitAnswerMutation.isPending ? 'Evaluating...' : 'Submit Answer'}
                </Button>
              </div>
            </form>

            {turnHistory.length > 0 && (
              <div className="space-y-1.5 border-t pt-3" data-testid="interview-turn-history">
                <p className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                  Previous Turns ({turnHistory.length})
                </p>
                <div className="space-y-1.5">
                  {turnHistory.map((turn, idx) => (
                    <div key={idx} className="rounded border bg-muted/20 p-2 text-xs">
                      <p className="font-medium text-foreground">
                        Q{idx + 1}: {turn.question}
                      </p>
                      <p className="mt-0.5 line-clamp-2 text-muted-foreground">A: {turn.answer}</p>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </CardContent>
        </Card>
      )}

      {/* Interview Summary Scorecard on completion */}
      {lastTurn?.sessionCompleted && lastTurn.summaryReport && (
        <Card className="border-indigo-400/35 bg-gradient-to-br from-indigo-500/15 via-[#0F1422]/90 to-sky-500/10" data-testid="interview-final-scorecard">
          <CardHeader className="pb-2">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <CardTitle className="flex items-center gap-2 text-base text-sky-300">
                <Award className="h-4 w-4" />
                Final Interview Readiness Scorecard
              </CardTitle>
              <Badge variant="success" className="font-mono">
                Avg {lastTurn.summaryReport.averageScore}/100
              </Badge>
            </div>
            <CardDescription className="text-xs">
              {lastTurn.summaryReport.summaryMessage}
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-3 text-xs">
            <div className="grid gap-3 sm:grid-cols-3">
              {lastTurn.summaryReport.technicalDepthScore != null && (
                <div className="space-y-1 rounded border bg-background p-2.5">
                  <div className="flex items-center justify-between">
                    <span className="font-medium text-muted-foreground">Technical Depth</span>
                    <span className="font-mono font-semibold">
                      {lastTurn.summaryReport.technicalDepthScore}/100
                    </span>
                  </div>
                  <ProgressBar
                    value={lastTurn.summaryReport.technicalDepthScore}
                    label="Technical Depth"
                  />
                </div>
              )}
              {lastTurn.summaryReport.clarityScore != null && (
                <div className="space-y-1 rounded border bg-background p-2.5">
                  <div className="flex items-center justify-between">
                    <span className="font-medium text-muted-foreground">Clarity</span>
                    <span className="font-mono font-semibold">
                      {lastTurn.summaryReport.clarityScore}/100
                    </span>
                  </div>
                  <ProgressBar value={lastTurn.summaryReport.clarityScore} label="Clarity" />
                </div>
              )}
              {lastTurn.summaryReport.edgeCaseHandlingScore != null && (
                <div className="space-y-1 rounded border bg-background p-2.5">
                  <div className="flex items-center justify-between">
                    <span className="font-medium text-muted-foreground">Edge-Case Handling</span>
                    <span className="font-mono font-semibold">
                      {lastTurn.summaryReport.edgeCaseHandlingScore}/100
                    </span>
                  </div>
                  <ProgressBar
                    value={lastTurn.summaryReport.edgeCaseHandlingScore}
                    label="Edge-Case Handling"
                  />
                </div>
              )}
            </div>

            {lastTurn.summaryReport.actionableImprovements &&
              lastTurn.summaryReport.actionableImprovements.length > 0 && (
                <div className="space-y-1 rounded border bg-background p-3">
                  <p className="font-semibold text-foreground">Actionable Improvements</p>
                  <ul className="list-disc space-y-1 pl-4 text-muted-foreground">
                    {lastTurn.summaryReport.actionableImprovements.map((imp, idx) => (
                      <li key={idx}>{imp}</li>
                    ))}
                  </ul>
                </div>
              )}
          </CardContent>
        </Card>
      )}

      {/* Latest Turn Evaluation */}
      {lastTurn && <AiEvaluationCard evaluation={lastTurn.evaluation} />}

      {/* Standalone Quick Answer Evaluator */}
      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="flex items-center gap-2 text-base">
            <CheckCircle2 className="h-4 w-4 text-primary" />
            Standalone Answer Evaluator
          </CardTitle>
          <CardDescription className="text-xs">
            Paste any technical question and your draft response for instant rubric grading.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-3">
          {standaloneError && <Alert variant="destructive">{standaloneError}</Alert>}
          <div className="space-y-1">
            <Label htmlFor="standalone-q">Question Prompt</Label>
            <Input
              id="standalone-q"
              placeholder="e.g., How does ACID isolation prevent dirty reads in SQL databases?"
              value={standaloneQuestion}
              onChange={(e) => setStandaloneQuestion(e.target.value)}
            />
          </div>
          <div className="space-y-1">
            <Label htmlFor="standalone-a">Your Answer</Label>
            <Textarea
              id="standalone-a"
              rows={3}
              placeholder="Write your answer (min 10 chars)..."
              value={standaloneAnswer}
              onChange={(e) => setStandaloneAnswer(e.target.value)}
            />
          </div>
          <Button
            type="button"
            variant="outline"
            disabled={
              standaloneMutation.isPending ||
              standaloneQuestion.trim().length < 5 ||
              standaloneAnswer.trim().length < 10
            }
            onClick={() => standaloneMutation.mutate()}
          >
            {standaloneMutation.isPending ? 'Grading...' : 'Evaluate Answer'}
          </Button>
          {standaloneResult && <AiEvaluationCard evaluation={standaloneResult} />}
        </CardContent>
      </Card>

      {/* Past Evaluations */}
      {evaluationsQuery.data && evaluationsQuery.data.content.length > 0 && (
        <Card>
          <CardHeader className="pb-2">
            <CardTitle className="text-sm">Recent Evaluation History</CardTitle>
          </CardHeader>
          <CardContent className="space-y-2">
            {evaluationsQuery.data.content.map((e) => (
              <div key={e.id} className="flex flex-wrap items-center justify-between gap-2 rounded border px-3 py-2 text-xs">
                <div className="min-w-0 flex-1">
                  <p className="truncate font-medium">{e.questionText}</p>
                  <p className="text-muted-foreground">
                    {e.topicTitle || e.evaluationType} &middot; {new Date(e.createdAt).toLocaleDateString()}
                  </p>
                </div>
                <Badge variant={e.overallScore >= 75 ? 'success' : 'secondary'} className="font-mono">
                  {Math.round(e.overallScore)}/100
                </Badge>
              </div>
            ))}
          </CardContent>
        </Card>
      )}
    </div>
  );
}
