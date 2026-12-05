import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { CheckCircle2, Eye, HelpCircle, Sparkles } from 'lucide-react';
import { aiApi } from '@/features/ai/aiApi';
import { questionGeneratorSchema, type QuestionGeneratorValues } from '@/features/ai/aiSchemas';
import type { TopicOption } from '@/features/productivity/DailyGoalsPanel';
import { ApiClientError } from '@/lib/apiClient';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Select } from '@/components/ui/form-controls';
import { cn } from '@/lib/utils';
import type { GeneratedQuestionsDto } from '@/types/api';

export function PracticeGeneratorView({ topicOptions }: { topicOptions: TopicOption[] }) {
  const queryClient = useQueryClient();
  const [generatedSet, setGeneratedSet] = useState<GeneratedQuestionsDto | null>(null);
  const [selectedOptions, setSelectedOptions] = useState<Record<string, string>>({});
  const [revealedAnswers, setRevealedAnswers] = useState<Record<string, boolean>>({});
  const [revealedHints, setRevealedHints] = useState<Record<string, boolean>>({});
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const form = useForm<QuestionGeneratorValues>({
    resolver: zodResolver(questionGeneratorSchema),
    defaultValues: {
      topicId: topicOptions[0]?.topicId ?? '',
      questionType: 'MCQ',
      difficulty: 'INTERMEDIATE',
      count: 3,
    },
  });

  const generateMutation = useMutation({
    mutationFn: (vals: QuestionGeneratorValues) => {
      const topic = topicOptions.find((t) => t.topicId === vals.topicId);
      return aiApi.generateQuestions({
        domainId: topic?.domainId,
        topicId: vals.topicId,
        questionType: vals.questionType,
        difficulty: vals.difficulty,
        count: vals.count,
      });
    },
    onSuccess: async (data) => {
      setErrorMsg(null);
      setGeneratedSet(data);
      setSelectedOptions({});
      setRevealedAnswers({});
      setRevealedHints({});
      await queryClient.invalidateQueries({ queryKey: ['ai', 'quota'] });
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to generate practice questions');
    },
  });

  return (
    <div className="space-y-6">
      {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-base">
            <Sparkles className="h-4 w-4 text-primary" />
            Practice Question Generator
          </CardTitle>
          <CardDescription className="text-xs">
            Generate targeted MCQs, conceptual probes, coding prompts, or system scenarios from your syllabus.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <form
            onSubmit={form.handleSubmit((vals) => generateMutation.mutate(vals))}
            className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4"
          >
            <div className="space-y-1">
              <Label htmlFor="practice-topic">Topic</Label>
              <Select id="practice-topic" {...form.register('topicId')}>
                <option value="">Select Topic</option>
                {topicOptions.map((t) => (
                  <option key={t.topicId} value={t.topicId}>
                    {t.title} ({t.domainName})
                  </option>
                ))}
              </Select>
              {form.formState.errors.topicId && (
                <p className="text-xs text-destructive">{form.formState.errors.topicId.message}</p>
              )}
            </div>

            <div className="space-y-1">
              <Label htmlFor="practice-type">Question Type</Label>
              <Select id="practice-type" {...form.register('questionType')}>
                <option value="MCQ">MCQ</option>
                <option value="CONCEPTUAL">Conceptual</option>
                <option value="CODING">Coding</option>
                <option value="SCENARIO">Scenario</option>
              </Select>
            </div>

            <div className="space-y-1">
              <Label htmlFor="practice-difficulty">Difficulty</Label>
              <Select id="practice-difficulty" {...form.register('difficulty')}>
                <option value="BEGINNER">Beginner</option>
                <option value="INTERMEDIATE">Intermediate</option>
                <option value="ADVANCED">Advanced</option>
              </Select>
            </div>

            <div className="space-y-1">
              <Label htmlFor="practice-count">Count (1–10)</Label>
              <div className="flex gap-2">
                <Input id="practice-count" type="number" min={1} max={10} {...form.register('count')} />
                <Button type="submit" disabled={generateMutation.isPending}>
                  {generateMutation.isPending ? 'Generating...' : 'Generate'}
                </Button>
              </div>
              {form.formState.errors.count && (
                <p className="text-xs text-destructive">{form.formState.errors.count.message}</p>
              )}
            </div>
          </form>
        </CardContent>
      </Card>

      {generatedSet && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-sm font-semibold">
              {generatedSet.topicTitle} &middot; {generatedSet.questions.length} Question(s)
            </h2>
            <div className="flex flex-wrap items-center gap-1.5">
              {generatedSet.verifiedCitations?.map((cit) => (
                <Badge key={cit.sourceId} variant="secondary" title={cit.snippet} className="text-[11px]">
                  [{cit.sourceId}] {cit.documentTitle}
                </Badge>
              ))}
              <Badge variant="outline">{generatedSet.difficulty}</Badge>
            </div>
          </div>

          {generatedSet.questions.map((q, idx) => {
            const chosen = selectedOptions[q.id];
            const showAnswer = Boolean(revealedAnswers[q.id]);
            const showHints = Boolean(revealedHints[q.id]);
            return (
              <Card key={q.id}>
                <CardHeader className="pb-2">
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-xs font-semibold text-muted-foreground">Question {idx + 1}</span>
                    <Badge variant="secondary">{q.type}</Badge>
                  </div>
                  <CardTitle className="text-sm font-medium leading-relaxed">{q.prompt}</CardTitle>
                </CardHeader>
                <CardContent className="space-y-3">
                  {q.options && q.options.length > 0 && (
                    <div className="grid gap-2 sm:grid-cols-2">
                      {q.options.map((opt) => {
                        const isPicked = chosen === opt;
                        const isCorrect = showAnswer && opt === q.correctAnswer;
                        const isWrongPick = showAnswer && isPicked && opt !== q.correctAnswer;
                        return (
                          <button
                            key={opt}
                            type="button"
                            onClick={() => setSelectedOptions((prev) => ({ ...prev, [q.id]: opt }))}
                            className={cn(
                              'rounded-md border px-3 py-2 text-left text-xs transition-colors',
                              isCorrect && 'border-emerald-500 bg-emerald-500/10 font-medium',
                              isWrongPick && 'border-destructive bg-destructive/10',
                              !showAnswer && isPicked && 'border-primary bg-primary/10 font-medium',
                              !isPicked && !isCorrect && 'hover:bg-muted'
                            )}
                          >
                            {opt}
                          </button>
                        );
                      })}
                    </div>
                  )}

                  <div className="flex flex-wrap gap-2">
                    {q.hints.length > 0 && (
                      <Button
                        type="button"
                        size="sm"
                        variant="ghost"
                        onClick={() => setRevealedHints((prev) => ({ ...prev, [q.id]: !prev[q.id] }))}
                      >
                        <HelpCircle className="h-3.5 w-3.5" />
                        {showHints ? 'Hide Hints' : 'Show Hints'}
                      </Button>
                    )}
                    <Button
                      type="button"
                      size="sm"
                      variant="outline"
                      onClick={() => setRevealedAnswers((prev) => ({ ...prev, [q.id]: !prev[q.id] }))}
                    >
                      <Eye className="h-3.5 w-3.5" />
                      {showAnswer ? 'Hide Answer' : 'Reveal Answer & Explanation'}
                    </Button>
                  </div>

                  {showHints && q.hints.length > 0 && (
                    <ul className="list-disc space-y-0.5 pl-5 text-xs text-muted-foreground">
                      {q.hints.map((h, hIdx) => (
                        <li key={hIdx}>{h}</li>
                      ))}
                    </ul>
                  )}

                  {showAnswer && (
                    <div className="space-y-1.5 rounded-md border border-emerald-500/20 bg-emerald-500/5 p-3 text-xs">
                      <p className="flex items-center gap-1.5 font-semibold text-emerald-700 dark:text-emerald-400">
                        <CheckCircle2 className="h-3.5 w-3.5" />
                        Answer: {q.correctAnswer}
                      </p>
                      <p className="text-muted-foreground">{q.explanation}</p>
                    </div>
                  )}
                </CardContent>
              </Card>
            );
          })}
        </div>
      )}
    </div>
  );
}
