import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Calendar, CheckCircle2, ChevronLeft, ChevronRight, Plus, Target, Trash2 } from 'lucide-react';
import { productivityApi } from '@/features/productivity/productivityApi';
import { customGoalSchema, type CustomGoalFormValues } from '@/features/productivity/productivitySchemas';
import { ApiClientError } from '@/lib/apiClient';
import { ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Select } from '@/components/ui/form-controls';
import { cn } from '@/lib/utils';
import type { DailyGoalDto } from '@/types/api';

function shiftIsoDate(isoDate: string, deltaDays: number): string {
  const [y, m, d] = isoDate.split('-').map(Number);
  const dt = new Date(Date.UTC(y, m - 1, d));
  dt.setUTCDate(dt.getUTCDate() + deltaDays);
  return dt.toISOString().slice(0, 10);
}

export interface TopicOption {
  topicId: string;
  title: string;
  domainId: string;
  domainName: string;
}

export function DailyGoalsPanel({ topicOptions = [] }: { topicOptions?: TopicOption[] }) {
  const queryClient = useQueryClient();
  const [selectedDate, setSelectedDate] = useState<string | undefined>(undefined);
  const [selectedTopicId, setSelectedTopicId] = useState<string>('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const goalsQuery = useQuery({
    queryKey: ['productivity', 'goals', selectedDate ?? 'today'],
    queryFn: () => productivityApi.getGoals(selectedDate),
  });

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<CustomGoalFormValues>({
    resolver: zodResolver(customGoalSchema),
    defaultValues: { title: '', targetMinutes: '' },
  });

  const invalidateProductivity = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['productivity', 'goals'] }),
      queryClient.invalidateQueries({ queryKey: ['productivity', 'streak'] }),
      queryClient.invalidateQueries({ queryKey: ['productivity', 'heatmap'] }),
      queryClient.invalidateQueries({ queryKey: ['productivity', 'weekly-summary'] }),
    ]);
  };

  const toggleGoalMutation = useMutation({
    mutationFn: ({ goalId, completed }: { goalId: string; completed: boolean }) =>
      productivityApi.updateGoal(goalId, { completed }),
    onSuccess: async () => {
      setErrorMsg(null);
      await invalidateProductivity();
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Could not update goal.');
    },
  });

  const createCustomMutation = useMutation({
    mutationFn: (values: CustomGoalFormValues) => {
      const topicMatch = topicOptions.find((t) => t.topicId === selectedTopicId);
      const parsedMinutes =
        values.targetMinutes && values.targetMinutes.trim() !== ''
          ? Number(values.targetMinutes)
          : undefined;
      return productivityApi.createCustomGoal({
        goalDate: goalsQuery.data?.date ?? selectedDate,
        title: values.title,
        domainId: topicMatch?.domainId,
        topicId: topicMatch?.topicId,
        targetMinutes: parsedMinutes,
      });
    },
    onSuccess: async () => {
      setErrorMsg(null);
      reset();
      setSelectedTopicId('');
      await invalidateProductivity();
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Could not create custom goal.');
    },
  });

  const deleteCustomMutation = useMutation({
    mutationFn: (goalId: string) => productivityApi.deleteGoal(goalId),
    onSuccess: async () => {
      setErrorMsg(null);
      await invalidateProductivity();
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Could not delete goal.');
    },
  });

  const activeDate = goalsQuery.data?.date ?? selectedDate ?? '';

  return (
    <Card>
      <CardHeader className="space-y-3">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <CardTitle className="flex items-center gap-2 text-lg">
              <Target className="h-5 w-5 text-primary" />
              Daily Study Goals
            </CardTitle>
            <CardDescription>
              3 structured Core Slots + unlimited Custom Goals
              {goalsQuery.data ? ` · Timezone: ${goalsQuery.data.timezone}` : ''}
            </CardDescription>
          </div>

          <div className="flex flex-wrap items-center gap-1.5">
            <Button
              type="button"
              size="sm"
              variant="outline"
              aria-label="Previous day"
              disabled={!activeDate}
              onClick={() => activeDate && setSelectedDate(shiftIsoDate(activeDate, -1))}
            >
              <ChevronLeft className="h-4 w-4" />
            </Button>
            <div className="relative flex items-center">
              <Calendar className="pointer-events-none absolute left-2.5 h-3.5 w-3.5 text-muted-foreground" />
              <Input
                type="date"
                aria-label="Goal date"
                className="h-8 w-40 pl-8 text-xs"
                value={activeDate}
                onChange={(e) => setSelectedDate(e.target.value || undefined)}
              />
            </div>
            <Button
              type="button"
              size="sm"
              variant="outline"
              aria-label="Next day"
              disabled={!activeDate}
              onClick={() => activeDate && setSelectedDate(shiftIsoDate(activeDate, 1))}
            >
              <ChevronRight className="h-4 w-4" />
            </Button>
            <Button
              type="button"
              size="sm"
              variant={selectedDate === undefined ? 'secondary' : 'outline'}
              onClick={() => setSelectedDate(undefined)}
            >
              Today
            </Button>
          </div>
        </div>
      </CardHeader>

      <CardContent className="space-y-5">
        {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

        {goalsQuery.isLoading && <LoadingState message="Loading daily goals..." />}
        {goalsQuery.isError && (
          <ErrorState
            error={goalsQuery.error}
            fallbackMessage="Failed to load daily goals."
            onRetry={() => goalsQuery.refetch()}
          />
        )}

        {goalsQuery.data && (
          <>
            {/* 3 Core Goal Slots */}
            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <h3 className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                  Core Focus Slots (3 Daily Priorities)
                </h3>
                <Badge variant="outline">
                  {goalsQuery.data.coreGoals.filter((g) => g.completed).length} /{' '}
                  {goalsQuery.data.coreGoals.length} Done
                </Badge>
              </div>
              <div className="divide-y rounded-lg border bg-card">
                {goalsQuery.data.coreGoals.map((goal) => (
                  <GoalRow
                    key={goal.id}
                    goal={goal}
                    busy={toggleGoalMutation.isPending}
                    onToggle={(completed) =>
                      toggleGoalMutation.mutate({ goalId: goal.id, completed })
                    }
                  />
                ))}
              </div>
            </div>

            {/* Custom Goals */}
            <div className="space-y-2">
              <h3 className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                Custom Goals ({goalsQuery.data.customGoals.length})
              </h3>
              {goalsQuery.data.customGoals.length === 0 ? (
                <p className="rounded-lg border border-dashed p-3 text-xs text-muted-foreground">
                  No custom goals added for {goalsQuery.data.date}. Add extra practice or revision tasks below.
                </p>
              ) : (
                <div className="divide-y rounded-lg border bg-card">
                  {goalsQuery.data.customGoals.map((goal) => (
                    <GoalRow
                      key={goal.id}
                      goal={goal}
                      busy={toggleGoalMutation.isPending || deleteCustomMutation.isPending}
                      onToggle={(completed) =>
                        toggleGoalMutation.mutate({ goalId: goal.id, completed })
                      }
                      onDelete={() => deleteCustomMutation.mutate(goal.id)}
                    />
                  ))}
                </div>
              )}
            </div>

            {/* Inline Add Custom Goal Form */}
            <form
              onSubmit={handleSubmit((values) => createCustomMutation.mutate(values))}
              className="space-y-3 rounded-lg border bg-muted/30 p-3.5"
            >
              <p className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                Add Custom Goal
              </p>
              <div className="grid gap-2 sm:grid-cols-6">
                <div className="sm:col-span-3">
                  <Input
                    placeholder="e.g. Solve 3 tree recursion problems"
                    aria-label="Custom goal title"
                    {...register('title')}
                  />
                  {errors.title && (
                    <p className="mt-1 text-xs text-destructive">{errors.title.message}</p>
                  )}
                </div>
                <div className="sm:col-span-2">
                  <Select
                    aria-label="Link roadmap topic"
                    value={selectedTopicId}
                    onChange={(e) => setSelectedTopicId(e.target.value)}
                  >
                    <option value="">Optional topic link...</option>
                    {topicOptions.map((t) => (
                      <option key={t.topicId} value={t.topicId}>
                        {t.title} ({t.domainName})
                      </option>
                    ))}
                  </Select>
                </div>
                <div>
                  <Input
                    type="number"
                    min="1"
                    max="1440"
                    placeholder="Min"
                    aria-label="Target minutes"
                    {...register('targetMinutes')}
                  />
                  {errors.targetMinutes && (
                    <p className="mt-1 text-xs text-destructive">{errors.targetMinutes.message}</p>
                  )}
                </div>
              </div>
              <Button type="submit" size="sm" disabled={createCustomMutation.isPending}>
                <Plus className="h-3.5 w-3.5" />
                {createCustomMutation.isPending ? 'Adding...' : 'Add Custom Goal'}
              </Button>
            </form>
          </>
        )}
      </CardContent>
    </Card>
  );
}

function GoalRow({
  goal,
  busy,
  onToggle,
  onDelete,
}: {
  goal: DailyGoalDto;
  busy: boolean;
  onToggle: (completed: boolean) => void;
  onDelete?: () => void;
}) {
  return (
    <div className="flex items-start justify-between gap-3 p-3">
      <label className="flex flex-1 cursor-pointer items-start gap-3 text-sm">
        <input
          type="checkbox"
          className="mt-0.5 h-4 w-4 rounded border-input accent-primary"
          checked={goal.completed}
          disabled={busy}
          onChange={(e) => onToggle(e.target.checked)}
          aria-label={`Toggle ${goal.title}`}
        />
        <div className="flex-1 space-y-1">
          <div className="flex flex-wrap items-center gap-2">
            {goal.slotType === 'CORE' && (
              <Badge variant="default" className="text-[10px]">
                Core #{goal.slotNumber}
              </Badge>
            )}
            <span className={cn('font-medium', goal.completed && 'line-through text-muted-foreground')}>
              {goal.title}
            </span>
            {goal.completed && <CheckCircle2 className="h-3.5 w-3.5 text-emerald-600 dark:text-emerald-400" />}
          </div>
          <div className="flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
            {goal.topicTitle && <span>Topic: {goal.topicTitle}</span>}
            {goal.targetMinutes && <span>· Target: {goal.targetMinutes} min</span>}
          </div>
        </div>
      </label>

      {goal.slotType === 'CUSTOM' && onDelete && (
        <Button
          type="button"
          size="sm"
          variant="ghost"
          className="h-7 px-2 text-destructive hover:text-destructive"
          disabled={busy}
          aria-label={`Delete ${goal.title}`}
          onClick={onDelete}
        >
          <Trash2 className="h-3.5 w-3.5" />
        </Button>
      )}
    </div>
  );
}
