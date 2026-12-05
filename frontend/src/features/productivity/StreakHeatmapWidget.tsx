import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Award, Flame, TrendingUp } from 'lucide-react';
import { productivityApi } from '@/features/productivity/productivityApi';
import { ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Badge } from '@/components/ui/badge';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { cn } from '@/lib/utils';
import type { HeatmapDayDto } from '@/types/api';

const INTENSITY_CLASSES: Record<number, string> = {
  0: 'bg-muted',
  1: 'bg-emerald-200 dark:bg-emerald-950/80',
  2: 'bg-emerald-400 dark:bg-emerald-800',
  3: 'bg-emerald-500 dark:bg-emerald-600',
  4: 'bg-emerald-700 dark:bg-emerald-400',
};

export function StreakHeatmapWidget() {
  const [hoveredDay, setHoveredDay] = useState<HeatmapDayDto | null>(null);

  const streakQuery = useQuery({
    queryKey: ['productivity', 'streak'],
    queryFn: productivityApi.getStreak,
  });

  const heatmapQuery = useQuery({
    queryKey: ['productivity', 'heatmap', 90],
    queryFn: () => productivityApi.getHeatmap(90),
  });

  const weeklyQuery = useQuery({
    queryKey: ['productivity', 'weekly-summary'],
    queryFn: productivityApi.getWeeklySummary,
  });

  if (streakQuery.isLoading || heatmapQuery.isLoading || weeklyQuery.isLoading) {
    return <LoadingState message="Loading streak & study activity heatmap..." />;
  }

  if (streakQuery.isError || heatmapQuery.isError || weeklyQuery.isError) {
    return (
      <ErrorState
        error={streakQuery.error || heatmapQuery.error || weeklyQuery.error}
        fallbackMessage="Could not load streak metrics."
        onRetry={() => {
          streakQuery.refetch();
          heatmapQuery.refetch();
          weeklyQuery.refetch();
        }}
      />
    );
  }

  const streak = streakQuery.data!;
  const heatmap = heatmapQuery.data ?? [];
  const weekly = weeklyQuery.data!;
  const maxWeeklyMinutes = Math.max(30, ...weekly.days.map((d) => d.minutesStudied));

  return (
    <div className="space-y-6">
      {/* Top Streak & Weekly Stats */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Card>
          <CardHeader className="pb-2">
            <CardDescription>Current Streak</CardDescription>
            <CardTitle className="flex items-center gap-2 text-2xl font-bold">
              <Flame className="h-5 w-5 text-amber-500" />
              <span data-testid="current-streak-value">{streak.currentStreak}</span>
              <span className="text-sm font-normal text-muted-foreground">
                day{streak.currentStreak === 1 ? '' : 's'}
              </span>
            </CardTitle>
          </CardHeader>
          <CardContent className="pt-0">
            <Badge variant={streak.studiedToday ? 'success' : 'secondary'}>
              {streak.studiedToday ? 'Studied Today' : 'Log activity today'}
            </Badge>
          </CardContent>
        </Card>

        <Card>
          <CardHeader className="pb-2">
            <CardDescription>Longest Streak</CardDescription>
            <CardTitle className="flex items-center gap-2 text-2xl font-bold">
              <Award className="h-5 w-5 text-primary" />
              <span data-testid="longest-streak-value">{streak.longestStreak}</span>
              <span className="text-sm font-normal text-muted-foreground">
                day{streak.longestStreak === 1 ? '' : 's'}
              </span>
            </CardTitle>
          </CardHeader>
          <CardContent className="pt-0 text-xs text-muted-foreground">
            Today ({streak.todayDate}): {streak.todayMinutes} min · {streak.todayGoalsCompleted} goals
          </CardContent>
        </Card>

        <Card>
          <CardHeader className="pb-2">
            <CardDescription>Last 7 Days Total</CardDescription>
            <CardTitle className="flex items-center gap-2 font-mono text-2xl font-bold">
              <TrendingUp className="h-5 w-5 text-emerald-600 dark:text-emerald-400" />
              <span>{weekly.totalMinutes} min</span>
            </CardTitle>
          </CardHeader>
          <CardContent className="pt-0 text-xs text-muted-foreground">
            Avg {weekly.dailyAverageMinutes} min/day · {weekly.activeDaysCount}/7 active days
          </CardContent>
        </Card>

        <Card>
          <CardHeader className="pb-2">
            <CardDescription>Weekly Goals Done</CardDescription>
            <CardTitle className="font-mono text-2xl font-bold">
              {weekly.totalGoalsCompleted}
            </CardTitle>
          </CardHeader>
          <CardContent className="pt-0 text-xs text-muted-foreground">
            {weekly.startDate} to {weekly.endDate}
          </CardContent>
        </Card>
      </div>

      {/* 7-Day Activity Bar + 90-Day Heatmap */}
      <div className="grid gap-6 lg:grid-cols-5">
        <Card className="lg:col-span-2">
          <CardHeader className="pb-3">
            <CardTitle className="text-base">7-Day Study Breakdown</CardTitle>
            <CardDescription>Minutes studied per day in {weekly.timezone}</CardDescription>
          </CardHeader>
          <CardContent>
            <div className="flex h-36 items-end justify-between gap-2 pt-2">
              {weekly.days.map((d) => {
                const heightPct = Math.round((d.minutesStudied / maxWeeklyMinutes) * 100);
                return (
                  <div key={d.date} className="flex flex-1 flex-col items-center gap-1.5">
                    <span className="font-mono text-[10px] text-muted-foreground">
                      {d.minutesStudied > 0 ? `${d.minutesStudied}m` : ''}
                    </span>
                    <div className="flex h-24 w-full items-end rounded bg-muted/40 p-0.5">
                      <div
                        className="w-full rounded-sm bg-primary transition-all"
                        style={{ height: `${Math.max(d.minutesStudied > 0 ? 8 : 0, heightPct)}%` }}
                        title={`${d.date}: ${d.minutesStudied} min, ${d.goalsCompleted} goals`}
                      />
                    </div>
                    <span className="font-mono text-[10px] text-muted-foreground">
                      {d.date.slice(5)}
                    </span>
                  </div>
                );
              })}
            </div>
          </CardContent>
        </Card>

        <Card className="lg:col-span-3">
          <CardHeader className="pb-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <CardTitle className="text-base">90-Day Consistency Heatmap</CardTitle>
                <CardDescription>
                  {hoveredDay
                    ? `${hoveredDay.date}: ${hoveredDay.minutesStudied} min studied · ${hoveredDay.goalsCompleted} goal(s) completed`
                    : 'Hover or focus a square to inspect daily minutes and goals.'}
                </CardDescription>
              </div>
              <div className="flex items-center gap-1 text-[10px] text-muted-foreground">
                <span>Less</span>
                {[0, 1, 2, 3, 4].map((lvl) => (
                  <span
                    key={lvl}
                    className={cn('h-3 w-3 rounded-[2px] border border-border/40', INTENSITY_CLASSES[lvl])}
                  />
                ))}
                <span>More</span>
              </div>
            </div>
          </CardHeader>
          <CardContent>
            <div
              className="grid gap-1"
              style={{ gridTemplateColumns: 'repeat(18, minmax(0, 1fr))' }}
              role="grid"
              aria-label="90-day study activity heatmap"
            >
              {heatmap.map((day) => {
                const tooltip = `${day.date}: ${day.minutesStudied} min, ${day.goalsCompleted} goals completed`;
                return (
                  <button
                    key={day.date}
                    type="button"
                    title={tooltip}
                    aria-label={tooltip}
                    onMouseEnter={() => setHoveredDay(day)}
                    onFocus={() => setHoveredDay(day)}
                    className={cn(
                      'aspect-square w-full rounded-[3px] border border-border/30 transition-transform hover:scale-110 focus:outline-none focus:ring-2 focus:ring-ring',
                      INTENSITY_CLASSES[day.intensityLevel] ?? INTENSITY_CLASSES[0]
                    )}
                  />
                );
              })}
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
