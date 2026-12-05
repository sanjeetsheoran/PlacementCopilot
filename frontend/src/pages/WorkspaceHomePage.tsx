import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  Activity,
  Archive,
  ArrowRight,
  Bell,
  Briefcase,
  CheckCircle2,
  Clock,
  FileText,
  Flame,
  Layers,
  MailWarning,
  Map,
  Sparkles,
  TrendingUp,
  UserCog,
} from 'lucide-react';
import { useAuth } from '@/features/auth/AuthContext';
import { profileApi } from '@/features/profile/profileApi';
import { analyticsApi } from '@/features/dashboard/analyticsApi';
import { APPLICATION_STAGE_LABELS, APPLICATION_STAGES } from '@/features/applications/applicationSchemas';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Alert } from '@/components/ui/alert';
import { ProgressBar } from '@/components/shared/ProgressBar';
import { cn } from '@/lib/utils';

type TrendWindow = 7 | 14 | 30;

function buildSmoothCurvePaths(values: number[], width: number, height: number, padY = 14) {
  if (values.length === 0) {
    return { linePath: '', areaPath: '', coords: [] as Array<{ x: number; y: number }> };
  }
  const maxVal = Math.max(1, ...values);
  const usableH = height - padY * 2;
  const stepX = values.length > 1 ? width / (values.length - 1) : width / 2;

  const coords = values.map((v, idx) => {
    const x = values.length > 1 ? idx * stepX : width / 2;
    const y = padY + usableH - (v / maxVal) * usableH;
    return { x, y };
  });

  if (coords.length === 1) {
    const p = coords[0];
    return {
      linePath: `M 0 ${p.y.toFixed(1)} L ${width} ${p.y.toFixed(1)}`,
      areaPath: `M 0 ${height} L 0 ${p.y.toFixed(1)} L ${width} ${p.y.toFixed(1)} L ${width} ${height} Z`,
      coords,
    };
  }

  let linePath = `M ${coords[0].x.toFixed(1)} ${coords[0].y.toFixed(1)}`;
  for (let i = 0; i < coords.length - 1; i++) {
    const curr = coords[i];
    const next = coords[i + 1];
    const ctrlX = ((curr.x + next.x) / 2).toFixed(1);
    linePath += ` C ${ctrlX} ${curr.y.toFixed(1)}, ${ctrlX} ${next.y.toFixed(1)}, ${next.x.toFixed(1)} ${next.y.toFixed(1)}`;
  }

  const last = coords[coords.length - 1];
  const areaPath = `${linePath} L ${last.x.toFixed(1)} ${height} L ${coords[0].x.toFixed(1)} ${height} Z`;
  return { linePath, areaPath, coords };
}

export function WorkspaceHomePage() {
  const { user, isAdmin } = useAuth();
  const [trendWindow, setTrendWindow] = useState<TrendWindow>(30);

  const profileQuery = useQuery({
    queryKey: ['profile', 'me'],
    queryFn: profileApi.getMyProfile,
    enabled: !isAdmin,
    retry: 1,
  });

  const overviewQuery = useQuery({
    queryKey: ['analytics', 'overview'],
    queryFn: analyticsApi.getOverview,
    enabled: !isAdmin,
    retry: false,
  });

  const trendQuery = useQuery({
    queryKey: ['analytics', 'trend', 30],
    queryFn: () => analyticsApi.getTrend(30),
    enabled: !isAdmin,
    retry: false,
  });

  const overview = overviewQuery.data;
  const allTrendPoints = trendQuery.data?.points ?? [];
  const visibleTrendPoints = allTrendPoints.slice(-trendWindow);
  const totalTrendMinutes = visibleTrendPoints.reduce((acc, p) => acc + p.studyMinutes, 0);
  const totalTrendGoals = visibleTrendPoints.reduce((acc, p) => acc + p.goalsCompleted, 0);
  const totalTrendApps = visibleTrendPoints.reduce((acc, p) => acc + p.applicationsCreated, 0);

  const chartGeometry = buildSmoothCurvePaths(
    visibleTrendPoints.map((p) => p.studyMinutes),
    600,
    136
  );

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#211917] dark:text-white">
            Welcome, {user?.fullName}
          </h1>
          <p className="text-sm text-muted-foreground">
            Domain Selection, Canonical Syllabus &amp; Smart Roadmap Workspace
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button
            asChild
            className="rounded-full bg-[#2a201d] px-4 py-2 text-sm text-white shadow-sm hover:bg-[#3d2e2a] dark:bg-[#802339] dark:hover:bg-[#962943]"
          >
            <Link to="/app/roadmap">
              <Map className="h-4 w-4" />
              My Roadmaps
            </Link>
          </Button>
          <Button asChild variant="outline" className="rounded-full px-4 py-2 text-sm">
            <Link to="/app/profile">
              <UserCog className="h-4 w-4" />
              Edit Profile &amp; Security
            </Link>
          </Button>
        </div>
      </div>

      <div className="grid gap-4 md:grid-cols-3">
        <Card className="transition-transform duration-200 hover:-translate-y-0.5">
          <CardHeader className="pb-2">
            <CardDescription>Account Status</CardDescription>
            <CardTitle className="flex items-center gap-2 text-base">
              <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400" />
              {user?.active ? 'Active' : 'Inactive'}
            </CardTitle>
          </CardHeader>
          <CardContent className="text-xs text-muted-foreground">
            Roles: {user?.roles.join(', ')}
          </CardContent>
        </Card>

        <Card className="transition-transform duration-200 hover:-translate-y-0.5">
          <CardHeader className="pb-2">
            <CardDescription>Email Verification</CardDescription>
            <CardTitle className="flex items-center gap-2 text-base">
              {user?.emailVerified ? (
                <>
                  <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400" />
                  Verified
                </>
              ) : (
                <>
                  <MailWarning className="h-4 w-4 text-amber-600 dark:text-amber-400" />
                  Pending Verification
                </>
              )}
            </CardTitle>
          </CardHeader>
          <CardContent className="text-xs text-muted-foreground">{user?.email}</CardContent>
        </Card>

        <Card className="transition-transform duration-200 hover:-translate-y-0.5">
          <CardHeader className="pb-2">
            <CardDescription>Daily Study Target</CardDescription>
            <CardTitle className="flex items-center gap-2 text-base">
              <Clock className="h-4 w-4 text-[#7f2238] dark:text-rose-300" />
              {isAdmin
                ? 'Admin Account'
                : profileQuery.isLoading
                  ? 'Loading...'
                  : `${profileQuery.data?.dailyStudyMinutesTarget ?? 120} min / day`}
            </CardTitle>
          </CardHeader>
          <CardContent className="text-xs text-muted-foreground">
            {isAdmin
              ? 'Administrator role active'
              : profileQuery.data?.timezone || 'Configured in Profile'}
          </CardContent>
        </Card>
      </div>

      {!isAdmin && overview && (
        <div className="space-y-4">
          {/* V63 4-Column KPI Row: 1 Featured Crimson-Burgundy Card + 3 Light Frosted Glass Cards */}
          <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-4">
            <Card className="border-white/20 bg-gradient-to-br from-[#6e1e30] via-[#802339] to-[#49121f] p-5 text-white shadow-lg transition-transform duration-200 hover:-translate-y-1 dark:from-[#6e1e30] dark:via-[#802339] dark:to-[#49121f]">
              <div className="flex items-center justify-between">
                <span className="flex h-9 w-9 items-center justify-center rounded-full bg-white/15 text-white">
                  <Sparkles className="h-4 w-4" />
                </span>
                <span className="rounded-full bg-white px-2.5 py-0.5 text-xs font-semibold text-[#6e1e30]">
                  {overview.readiness.tracks.length} track(s)
                </span>
              </div>
              <div className="mt-4 space-y-2">
                <p className="text-xs font-medium text-white/75">Overall Readiness</p>
                <p className="font-mono text-2xl font-bold tracking-tight text-white">
                  {overview.readiness.overallReadinessPercent.toFixed(1)}%
                </p>
                <ProgressBar
                  value={overview.readiness.overallReadinessPercent}
                  label="Overall readiness"
                  className="bg-white/20"
                  indicatorClassName="bg-white"
                />
                <p className="text-[11px] text-white/75">
                  {overview.readiness.tracks.length} enrolled domain(s)
                </p>
              </div>
            </Card>

            <Card className="border-white/70 bg-white/75 p-5 shadow-sm backdrop-blur-md transition-transform duration-200 hover:-translate-y-1 dark:border-white/10 dark:bg-[#231b18]/80">
              <div className="flex items-center justify-between">
                <span className="flex h-9 w-9 items-center justify-center rounded-full bg-amber-500/15 text-amber-600 dark:text-amber-400">
                  <Flame className="h-4 w-4" />
                </span>
                <span
                  className={cn(
                    'rounded-full px-2.5 py-0.5 text-xs font-semibold',
                    overview.studiedToday
                      ? 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300'
                      : 'bg-rose-500/15 text-rose-700 dark:text-rose-300'
                  )}
                >
                  {overview.studiedToday ? 'Active' : 'Pending'}
                </span>
              </div>
              <div className="mt-4 space-y-1">
                <p className="text-xs font-medium text-muted-foreground">Study Streak &amp; Today</p>
                <p className="font-mono text-2xl font-bold tracking-tight text-[#211917] dark:text-white">
                  {overview.currentStreak}d
                </p>
                <p className="text-xs text-muted-foreground">
                  Today: {overview.todayMinutes} min · Longest: {overview.longestStreak}d
                </p>
                <p className="text-xs text-muted-foreground">
                  Core goals: {overview.todayCoreGoalsCompleted}/{overview.todayCoreGoalsTotal}
                </p>
              </div>
            </Card>

            <Card className="border-white/70 bg-white/75 p-5 shadow-sm backdrop-blur-md transition-transform duration-200 hover:-translate-y-1 dark:border-white/10 dark:bg-[#231b18]/80">
              <div className="flex items-center justify-between">
                <span className="flex h-9 w-9 items-center justify-center rounded-full bg-[#7f2238]/10 text-[#7f2238] dark:bg-rose-500/20 dark:text-rose-300">
                  <Activity className="h-4 w-4" />
                </span>
                <span className="rounded-full bg-emerald-500/15 px-2.5 py-0.5 text-xs font-semibold text-emerald-700 dark:text-emerald-300">
                  {overview.weeklyActiveDays}/7 days
                </span>
              </div>
              <div className="mt-4 space-y-1">
                <p className="text-xs font-medium text-muted-foreground">7-Day Study Velocity</p>
                <p className="font-mono text-2xl font-bold tracking-tight text-[#211917] dark:text-white">
                  {overview.weeklyStudyMinutes} min
                </p>
                <p className="text-xs text-muted-foreground">
                  Daily avg: {overview.weeklyDailyAverageMinutes.toFixed(0)} min/day
                </p>
                <p className="text-xs text-muted-foreground">
                  Active study days: {overview.weeklyActiveDays} / 7
                </p>
              </div>
            </Card>

            <Card className="border-white/70 bg-white/75 p-5 shadow-sm backdrop-blur-md transition-transform duration-200 hover:-translate-y-1 dark:border-white/10 dark:bg-[#231b18]/80">
              <div className="flex items-center justify-between">
                <span className="flex h-9 w-9 items-center justify-center rounded-full bg-[#7f2238]/10 text-[#7f2238] dark:bg-rose-500/20 dark:text-rose-300">
                  <Briefcase className="h-4 w-4" />
                </span>
                <span className="rounded-full bg-emerald-500/15 px-2.5 py-0.5 text-xs font-semibold text-emerald-700 dark:text-emerald-300">
                  {overview.latestAtsScore !== null ? `ATS ${overview.latestAtsScore}%` : 'Pipeline'}
                </span>
              </div>
              <div className="mt-4 space-y-1">
                <p className="text-xs font-medium text-muted-foreground">Prep &amp; Pipeline Signals</p>
                <p className="font-mono text-2xl font-bold tracking-tight text-[#211917] dark:text-white">
                  {overview.totalApplications} apps
                </p>
                <p className="text-xs text-muted-foreground">
                  Latest ATS:{' '}
                  {overview.latestAtsScore !== null ? `${overview.latestAtsScore}/100` : 'No scan yet'}
                </p>
                <p className="text-xs text-muted-foreground">
                  AI Mock Avg:{' '}
                  {overview.averageEvaluationScore !== null
                    ? `${overview.averageEvaluationScore.toFixed(1)}/100`
                    : 'No evals yet'}
                  {` · Unread alerts: ${overview.unreadNotifications}`}
                </p>
              </div>
            </Card>
          </div>

          <div className="grid gap-4 lg:grid-cols-2">
            <Card className="rounded-3xl border-white/70 bg-white/80 p-6 shadow-sm backdrop-blur-md dark:border-white/10 dark:bg-[#231b18]/80">
              <CardHeader className="p-0 pb-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <CardTitle className="flex items-center gap-2 text-base">
                      <Briefcase className="h-4 w-4 text-[#7f2238] dark:text-rose-300" />
                      Application Pipeline Funnel
                    </CardTitle>
                    <CardDescription className="text-xs">
                      Live stage breakdown from PostgreSQL job_applications
                    </CardDescription>
                  </div>
                  <Button asChild size="sm" variant="outline" className="rounded-full">
                    <Link to="/app/applications">
                      Open Kanban
                      <ArrowRight className="h-3.5 w-3.5" />
                    </Link>
                  </Button>
                </div>
              </CardHeader>
              <CardContent className="grid grid-cols-2 gap-2.5 p-0 sm:grid-cols-3">
                {APPLICATION_STAGES.map((stage) => (
                  <div
                    key={stage}
                    className="rounded-xl border border-black/5 bg-[#f4eee8]/70 px-3 py-2.5 dark:border-white/10 dark:bg-white/5"
                  >
                    <p className="text-[11px] font-medium text-muted-foreground">
                      {APPLICATION_STAGE_LABELS[stage]}
                    </p>
                    <p className="mt-0.5 font-mono text-lg font-bold text-[#211917] dark:text-white">
                      {overview.applicationFunnel[stage] ?? 0}
                    </p>
                  </div>
                ))}
              </CardContent>
            </Card>

            <Card className="rounded-3xl border-white/70 bg-white/80 p-6 shadow-sm backdrop-blur-md dark:border-white/10 dark:bg-[#231b18]/80">
              <CardHeader className="p-0 pb-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <CardTitle className="flex items-center gap-2 text-base">
                      <TrendingUp className="h-4 w-4 text-[#7f2238] dark:text-rose-300" />
                      30-Day Activity Trend
                    </CardTitle>
                    <CardDescription className="text-xs">
                      {trendQuery.data
                        ? `${totalTrendMinutes} min studied · ${totalTrendGoals} goals · ${totalTrendApps} apps`
                        : 'Loading 30-day history...'}
                    </CardDescription>
                  </div>
                  <div className="flex items-center gap-1.5">
                    {([7, 14, 30] as TrendWindow[]).map((days) => (
                      <button
                        key={days}
                        type="button"
                        onClick={() => setTrendWindow(days)}
                        className={cn(
                          'rounded-full px-2.5 py-1 text-[11px] font-medium transition-colors',
                          trendWindow === days
                            ? 'bg-[#231b18] text-white'
                            : 'bg-black/5 text-[#5c4f4b] hover:bg-black/10 dark:bg-white/10 dark:text-white/70'
                        )}
                      >
                        {days}D
                      </button>
                    ))}
                    <Button asChild size="sm" variant="outline" className="ml-1 rounded-full">
                      <Link to="/app/productivity">
                        Log Study
                        <ArrowRight className="h-3.5 w-3.5" />
                      </Link>
                    </Button>
                  </div>
                </div>
              </CardHeader>
              <CardContent className="p-0">
                {visibleTrendPoints.length > 0 ? (
                  <div className="space-y-2">
                    <div
                      className="relative rounded-2xl border border-black/5 bg-[#f4eee8]/50 p-3 dark:border-white/10 dark:bg-black/20"
                      aria-label="30-day study minutes trend chart"
                    >
                      <svg
                        viewBox="0 0 600 136"
                        className="h-28 w-full overflow-visible"
                        preserveAspectRatio="none"
                      >
                        <defs>
                          <linearGradient id="v63TrendFill" x1="0" y1="0" x2="0" y2="1">
                            <stop offset="0%" stopColor="#802339" stopOpacity="0.32" />
                            <stop offset="65%" stopColor="#d97757" stopOpacity="0.14" />
                            <stop offset="100%" stopColor="#802339" stopOpacity="0.0" />
                          </linearGradient>
                        </defs>
                        {[32, 68, 104].map((yPos) => (
                          <line
                            key={yPos}
                            x1="0"
                            y1={yPos}
                            x2="600"
                            y2={yPos}
                            stroke="currentColor"
                            strokeOpacity="0.08"
                            strokeDasharray="4 4"
                          />
                        ))}
                        {chartGeometry.areaPath && (
                          <path d={chartGeometry.areaPath} fill="url(#v63TrendFill)" />
                        )}
                        {chartGeometry.linePath && (
                          <path
                            d={chartGeometry.linePath}
                            fill="none"
                            stroke="#802339"
                            strokeWidth="2.5"
                            strokeLinecap="round"
                          />
                        )}
                        {chartGeometry.coords.map((pt, idx) => {
                          const dataPt = visibleTrendPoints[idx];
                          if (!dataPt || dataPt.studyMinutes === 0) return null;
                          return (
                            <circle
                              key={dataPt.date}
                              cx={pt.x}
                              cy={pt.y}
                              r="3"
                              fill="#802339"
                              stroke="#ffffff"
                              strokeWidth="1.5"
                            >
                              <title>{`${dataPt.date}: ${dataPt.studyMinutes}m, ${dataPt.goalsCompleted} goals, ${dataPt.applicationsCreated} apps`}</title>
                            </circle>
                          );
                        })}
                      </svg>
                    </div>
                    <div className="flex justify-between text-[10px] text-muted-foreground">
                      <span>{visibleTrendPoints[0]?.date}</span>
                      <span>{visibleTrendPoints[visibleTrendPoints.length - 1]?.date}</span>
                    </div>
                  </div>
                ) : (
                  <p className="text-xs text-muted-foreground">
                    No activity trend points recorded yet.
                  </p>
                )}
              </CardContent>
            </Card>
          </div>

          {overview.nextRecommendedTopics.length > 0 && (
            <Card>
              <CardHeader className="pb-2">
                <CardTitle className="text-base">Next Recommended Topics</CardTitle>
                <CardDescription className="text-xs">
                  Unlocked topics prioritized by your roadmap prerequisite graph
                </CardDescription>
              </CardHeader>
              <CardContent className="grid gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
                {overview.nextRecommendedTopics.slice(0, 3).map((topic) => (
                  <Link
                    key={topic.topicId}
                    to={`/app/roadmap/topics/${topic.topicId}`}
                    className="rounded-xl border border-black/5 bg-[#f4eee8]/70 p-3.5 transition-all hover:border-[#7f2238]/30 hover:bg-white dark:border-white/10 dark:bg-white/5 dark:hover:bg-white/10"
                  >
                    <p className="text-xs font-semibold text-[#7f2238] dark:text-rose-300">
                      {topic.primaryDomainName}
                    </p>
                    <p className="mt-0.5 text-sm font-semibold">{topic.title}</p>
                    <p className="mt-1 text-[11px] text-muted-foreground">
                      {topic.difficulty} · ~{topic.estimatedHours}h
                    </p>
                  </Link>
                ))}
              </CardContent>
            </Card>
          )}
        </div>
      )}

      {!isAdmin && (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          <Card className="transition-transform duration-200 hover:-translate-y-0.5">
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <FileText className="h-4 w-4 text-[#7f2238] dark:text-rose-300" />
                Resume &amp; JD Match
              </CardTitle>
              <CardDescription className="text-xs">
                Upload PDF/DOCX resumes, run ATS review, and map JD skill gaps.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <Button asChild size="sm" variant="outline">
                <Link to="/app/resumes">Open Resumes</Link>
              </Button>
            </CardContent>
          </Card>

          <Card className="transition-transform duration-200 hover:-translate-y-0.5">
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <Sparkles className="h-4 w-4 text-[#7f2238] dark:text-rose-300" />
                AI Coach &amp; Mock
              </CardTitle>
              <CardDescription className="text-xs">
                Study Assistant, Mock Interview, Practice Drills &amp; Mentor.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <Button asChild size="sm" variant="outline">
                <Link to="/app/ai">Open AI Hub</Link>
              </Button>
            </CardContent>
          </Card>

          <Card className="transition-transform duration-200 hover:-translate-y-0.5">
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <Layers className="h-4 w-4 text-[#7f2238] dark:text-rose-300" />
                Career Domains
              </CardTitle>
              <CardDescription className="text-xs">
                Enroll in one or multiple tracks alongside Common Foundation.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <Button asChild size="sm" variant="outline">
                <Link to="/app/domains">Choose Domains</Link>
              </Button>
            </CardContent>
          </Card>

          <Card className="transition-transform duration-200 hover:-translate-y-0.5">
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <Map className="h-4 w-4 text-[#7f2238] dark:text-rose-300" />
                Smart Roadmaps
              </CardTitle>
              <CardDescription className="text-xs">
                Follow prerequisite-unlocked topics and level-2 subtopic checklists.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <Button asChild size="sm" variant="outline">
                <Link to="/app/roadmap">Open Roadmaps</Link>
              </Button>
            </CardContent>
          </Card>

          <Card className="transition-transform duration-200 hover:-translate-y-0.5">
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <Flame className="h-4 w-4 text-[#7f2238] dark:text-rose-300" />
                Daily Productivity
              </CardTitle>
              <CardDescription className="text-xs">
                3 core daily goals, live timer, and 90-day streak heatmap.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <Button asChild size="sm" variant="outline">
                <Link to="/app/productivity">Track Today</Link>
              </Button>
            </CardContent>
          </Card>

          <Card className="transition-transform duration-200 hover:-translate-y-0.5">
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <Briefcase className="h-4 w-4 text-[#7f2238] dark:text-rose-300" />
                Job Application Tracker
              </CardTitle>
              <CardDescription className="text-xs">
                Manage your 6-stage Kanban pipeline and immutable application timeline.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <Button asChild size="sm" variant="outline">
                <Link to="/app/applications">Open Job Tracker</Link>
              </Button>
            </CardContent>
          </Card>

          <Card className="transition-transform duration-200 hover:-translate-y-0.5">
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <Bell className="h-4 w-4 text-[#7f2238] dark:text-rose-300" />
                Alerts &amp; Notifications
              </CardTitle>
              <CardDescription className="text-xs">
                Review streak alerts, interview milestones, and notification toggles.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <Button asChild size="sm" variant="outline">
                <Link to="/app/notifications">Open Notifications</Link>
              </Button>
            </CardContent>
          </Card>

          <Card className="transition-transform duration-200 hover:-translate-y-0.5">
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <Archive className="h-4 w-4 text-[#7f2238] dark:text-rose-300" />
                Completed Vault
              </CardTitle>
              <CardDescription className="text-xs">
                Review finished canonical topics and edit your revision notes.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <Button asChild size="sm" variant="outline">
                <Link to="/app/vault">Open Vault</Link>
              </Button>
            </CardContent>
          </Card>
        </div>
      )}

      {!isAdmin && profileQuery.isError && (
        <Alert variant="destructive">
          Could not load your student profile. Please try refreshing the page.
        </Alert>
      )}

      {!isAdmin && profileQuery.data && (
        <Card>
          <CardHeader>
            <CardTitle>Student Profile Summary</CardTitle>
            <CardDescription>
              Live profile data loaded from PostgreSQL via authenticated API.
            </CardDescription>
          </CardHeader>
          <CardContent className="grid gap-4 text-sm sm:grid-cols-2">
            <div>
              <p className="text-xs text-muted-foreground">Target Role</p>
              <p className="font-medium">{profileQuery.data.targetRole || 'Not set yet'}</p>
            </div>
            <div>
              <p className="text-xs text-muted-foreground">Experience Level</p>
              <Badge variant="secondary" className="mt-0.5">
                {profileQuery.data.experienceLevel}
              </Badge>
            </div>
            <div>
              <p className="text-xs text-muted-foreground">College / Institution</p>
              <p className="font-medium">{profileQuery.data.collegeName || 'Not set yet'}</p>
            </div>
            <div>
              <p className="text-xs text-muted-foreground">Degree &amp; Graduation</p>
              <p className="font-medium">
                {profileQuery.data.degree || '—'}
                {profileQuery.data.graduationYear ? ` · ${profileQuery.data.graduationYear}` : ''}
              </p>
            </div>
          </CardContent>
        </Card>
      )}
    </div>
  );
}
