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
          <h1 className="text-2xl font-bold tracking-tight text-[#F8FAFC]">
            Welcome, {user?.fullName}
          </h1>
          <p className="text-sm text-[#94A3B8]">
            Domain Selection, Canonical Syllabus &amp; Smart Roadmap Workspace
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button
            asChild
            className="rounded-full bg-[#6366F1] px-4 py-2 text-sm text-white shadow-md shadow-indigo-500/25 hover:bg-[#818CF8]"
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
            <CardDescription className="text-[#94A3B8]">Account Status</CardDescription>
            <CardTitle className="flex items-center gap-2 text-base text-[#F8FAFC]">
              <CheckCircle2 className="h-4 w-4 text-[#38BDF8]" />
              {user?.active ? 'Active' : 'Inactive'}
            </CardTitle>
          </CardHeader>
          <CardContent className="text-xs text-[#94A3B8]">
            Roles: {user?.roles.join(', ')}
          </CardContent>
        </Card>

        <Card className="transition-transform duration-200 hover:-translate-y-0.5">
          <CardHeader className="pb-2">
            <CardDescription className="text-[#94A3B8]">Email Verification</CardDescription>
            <CardTitle className="flex items-center gap-2 text-base text-[#F8FAFC]">
              {user?.emailVerified ? (
                <>
                  <CheckCircle2 className="h-4 w-4 text-[#38BDF8]" />
                  Verified
                </>
              ) : (
                <>
                  <MailWarning className="h-4 w-4 text-[#F59E0B]" />
                  Pending Verification
                </>
              )}
            </CardTitle>
          </CardHeader>
          <CardContent className="text-xs text-[#94A3B8]">{user?.email}</CardContent>
        </Card>

        <Card className="transition-transform duration-200 hover:-translate-y-0.5">
          <CardHeader className="pb-2">
            <CardDescription className="text-[#94A3B8]">Daily Study Target</CardDescription>
            <CardTitle className="flex items-center gap-2 text-base text-[#F8FAFC]">
              <Clock className="h-4 w-4 text-indigo-300" />
              {isAdmin
                ? 'Admin Account'
                : profileQuery.isLoading
                  ? 'Loading...'
                  : `${profileQuery.data?.dailyStudyMinutesTarget ?? 120} min / day`}
            </CardTitle>
          </CardHeader>
          <CardContent className="text-xs text-[#94A3B8]">
            {isAdmin
              ? 'Administrator role active'
              : profileQuery.data?.timezone || 'Configured in Profile'}
          </CardContent>
        </Card>
      </div>

      {!isAdmin && overview && (
        <div className="space-y-4">
          {/* Midnight Indigo-Gold 4-Column KPI Row */}
          <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-4">
            {/* Featured Indigo-to-Violet Placement Readiness Card + Champagne Gold Badge */}
            <Card className="border-indigo-300/30 bg-gradient-to-br from-[#4F46E5] via-[#6366F1] to-[#3B82F6] p-5 text-white shadow-lg shadow-indigo-500/25 transition-transform duration-200 hover:-translate-y-1 hover:border-indigo-200/60">
              <div className="flex items-center justify-between">
                <span className="flex h-9 w-9 items-center justify-center rounded-full bg-white/15 text-white">
                  <Sparkles className="h-4 w-4" />
                </span>
                <span className="rounded-full bg-[#F59E0B] px-2.5 py-0.5 text-xs font-semibold text-[#07090F] shadow-sm">
                  {overview.readiness.tracks.length} track(s)
                </span>
              </div>
              <div className="mt-4 space-y-2">
                <p className="text-xs font-medium text-indigo-100/85">Overall Readiness</p>
                <p className="font-mono text-2xl font-bold tracking-tight text-white">
                  {overview.readiness.overallReadinessPercent.toFixed(1)}%
                </p>
                <ProgressBar
                  value={overview.readiness.overallReadinessPercent}
                  label="Overall readiness"
                  className="bg-white/25"
                  indicatorClassName="bg-[#F59E0B]"
                />
                <p className="text-[11px] text-indigo-100/80">
                  {overview.readiness.tracks.length} enrolled domain(s)
                </p>
              </div>
            </Card>

            <Card className="p-5 transition-transform duration-200 hover:-translate-y-1">
              <div className="flex items-center justify-between">
                <span className="flex h-9 w-9 items-center justify-center rounded-full bg-amber-500/15 text-[#F59E0B]">
                  <Flame className="h-4 w-4" />
                </span>
                <span
                  className={cn(
                    'rounded-full border px-2.5 py-0.5 text-xs font-semibold',
                    overview.studiedToday
                      ? 'border-sky-400/30 bg-sky-500/15 text-sky-300'
                      : 'border-amber-400/30 bg-amber-500/15 text-amber-300'
                  )}
                >
                  {overview.studiedToday ? 'Active' : 'Pending'}
                </span>
              </div>
              <div className="mt-4 space-y-1">
                <p className="text-xs font-medium text-[#94A3B8]">Study Streak &amp; Today</p>
                <p className="font-mono text-2xl font-bold tracking-tight text-[#F8FAFC]">
                  {overview.currentStreak}d
                </p>
                <p className="text-xs text-[#94A3B8]">
                  Today: {overview.todayMinutes} min · Longest: {overview.longestStreak}d
                </p>
                <p className="text-xs text-[#94A3B8]">
                  Core goals: {overview.todayCoreGoalsCompleted}/{overview.todayCoreGoalsTotal}
                </p>
              </div>
            </Card>

            <Card className="p-5 transition-transform duration-200 hover:-translate-y-1">
              <div className="flex items-center justify-between">
                <span className="flex h-9 w-9 items-center justify-center rounded-full bg-indigo-500/15 text-indigo-300">
                  <Activity className="h-4 w-4" />
                </span>
                <span className="rounded-full border border-sky-400/30 bg-sky-500/15 px-2.5 py-0.5 text-xs font-semibold text-sky-300">
                  {overview.weeklyActiveDays}/7 days
                </span>
              </div>
              <div className="mt-4 space-y-1">
                <p className="text-xs font-medium text-[#94A3B8]">7-Day Study Velocity</p>
                <p className="font-mono text-2xl font-bold tracking-tight text-[#F8FAFC]">
                  {overview.weeklyStudyMinutes} min
                </p>
                <p className="text-xs text-[#94A3B8]">
                  Daily avg: {overview.weeklyDailyAverageMinutes.toFixed(0)} min/day
                </p>
                <p className="text-xs text-[#94A3B8]">
                  Active study days: {overview.weeklyActiveDays} / 7
                </p>
              </div>
            </Card>

            <Card className="p-5 transition-transform duration-200 hover:-translate-y-1">
              <div className="flex items-center justify-between">
                <span className="flex h-9 w-9 items-center justify-center rounded-full bg-sky-500/15 text-[#38BDF8]">
                  <Briefcase className="h-4 w-4" />
                </span>
                <span className="rounded-full border border-amber-400/30 bg-amber-500/15 px-2.5 py-0.5 text-xs font-semibold text-amber-300">
                  {overview.latestAtsScore !== null ? `ATS ${overview.latestAtsScore}%` : 'Pipeline'}
                </span>
              </div>
              <div className="mt-4 space-y-1">
                <p className="text-xs font-medium text-[#94A3B8]">Prep &amp; Pipeline Signals</p>
                <p className="font-mono text-2xl font-bold tracking-tight text-[#F8FAFC]">
                  {overview.totalApplications} apps
                </p>
                <p className="text-xs text-[#94A3B8]">
                  Latest ATS:{' '}
                  {overview.latestAtsScore !== null ? `${overview.latestAtsScore}/100` : 'No scan yet'}
                </p>
                <p className="text-xs text-[#94A3B8]">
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
            <Card className="rounded-3xl p-6">
              <CardHeader className="p-0 pb-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <CardTitle className="flex items-center gap-2 text-base text-[#F8FAFC]">
                      <Briefcase className="h-4 w-4 text-indigo-300" />
                      Application Pipeline Funnel
                    </CardTitle>
                    <CardDescription className="text-xs text-[#94A3B8]">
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
                    className="rounded-xl border border-white/10 bg-[#0B0F1A]/75 px-3 py-2.5 transition-colors hover:border-indigo-400/35"
                  >
                    <p className="text-[11px] font-medium text-[#94A3B8]">
                      {APPLICATION_STAGE_LABELS[stage]}
                    </p>
                    <p className="mt-0.5 font-mono text-lg font-bold text-[#F8FAFC]">
                      {overview.applicationFunnel[stage] ?? 0}
                    </p>
                  </div>
                ))}
              </CardContent>
            </Card>

            <Card className="rounded-3xl p-6">
              <CardHeader className="p-0 pb-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <CardTitle className="flex items-center gap-2 text-base text-[#F8FAFC]">
                      <TrendingUp className="h-4 w-4 text-[#38BDF8]" />
                      30-Day Activity Trend
                    </CardTitle>
                    <CardDescription className="text-xs text-[#94A3B8]">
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
                            ? 'bg-[#6366F1] text-white shadow-sm shadow-indigo-500/30'
                            : 'bg-white/[0.06] text-[#94A3B8] hover:bg-white/10 hover:text-[#F8FAFC]'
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
                      className="relative rounded-2xl border border-white/10 bg-[#0B0F1A]/80 p-3"
                      aria-label="30-day study minutes trend chart"
                    >
                      <svg
                        viewBox="0 0 600 136"
                        className="h-28 w-full overflow-visible"
                        preserveAspectRatio="none"
                      >
                        <defs>
                          <linearGradient id="obsidianTrendFill" x1="0" y1="0" x2="0" y2="1">
                            <stop offset="0%" stopColor="#6366F1" stopOpacity="0.38" />
                            <stop offset="60%" stopColor="#38BDF8" stopOpacity="0.16" />
                            <stop offset="100%" stopColor="#6366F1" stopOpacity="0.0" />
                          </linearGradient>
                          <linearGradient id="obsidianTrendLine" x1="0" y1="0" x2="1" y2="0">
                            <stop offset="0%" stopColor="#6366F1" />
                            <stop offset="100%" stopColor="#38BDF8" />
                          </linearGradient>
                        </defs>
                        {[32, 68, 104].map((yPos) => (
                          <line
                            key={yPos}
                            x1="0"
                            y1={yPos}
                            x2="600"
                            y2={yPos}
                            stroke="#94A3B8"
                            strokeOpacity="0.14"
                            strokeDasharray="4 4"
                          />
                        ))}
                        {chartGeometry.areaPath && (
                          <path d={chartGeometry.areaPath} fill="url(#obsidianTrendFill)" />
                        )}
                        {chartGeometry.linePath && (
                          <path
                            d={chartGeometry.linePath}
                            fill="none"
                            stroke="url(#obsidianTrendLine)"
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
                              r="3.2"
                              fill="#38BDF8"
                              stroke="#07090F"
                              strokeWidth="1.5"
                            >
                              <title>{`${dataPt.date}: ${dataPt.studyMinutes}m, ${dataPt.goalsCompleted} goals, ${dataPt.applicationsCreated} apps`}</title>
                            </circle>
                          );
                        })}
                      </svg>
                    </div>
                    <div className="flex justify-between text-[10px] text-[#94A3B8]">
                      <span>{visibleTrendPoints[0]?.date}</span>
                      <span>{visibleTrendPoints[visibleTrendPoints.length - 1]?.date}</span>
                    </div>
                  </div>
                ) : (
                  <p className="text-xs text-[#94A3B8]">
                    No activity trend points recorded yet.
                  </p>
                )}
              </CardContent>
            </Card>
          </div>

          {overview.nextRecommendedTopics.length > 0 && (
            <Card>
              <CardHeader className="pb-2">
                <CardTitle className="text-base text-[#F8FAFC]">Next Recommended Topics</CardTitle>
                <CardDescription className="text-xs text-[#94A3B8]">
                  Unlocked topics prioritized by your roadmap prerequisite graph
                </CardDescription>
              </CardHeader>
              <CardContent className="grid gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
                {overview.nextRecommendedTopics.slice(0, 3).map((topic) => (
                  <Link
                    key={topic.topicId}
                    to={`/app/roadmap/topics/${topic.topicId}`}
                    className="rounded-xl border border-white/10 bg-[#0B0F1A]/75 p-3.5 transition-all hover:border-indigo-400/40 hover:bg-white/[0.06]"
                  >
                    <p className="text-xs font-semibold text-indigo-300">
                      {topic.primaryDomainName}
                    </p>
                    <p className="mt-0.5 text-sm font-semibold text-[#F8FAFC]">{topic.title}</p>
                    <p className="mt-1 text-[11px] text-[#94A3B8]">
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
              <CardTitle className="flex items-center gap-2 text-base text-[#F8FAFC]">
                <FileText className="h-4 w-4 text-indigo-300" />
                Resume &amp; JD Match
              </CardTitle>
              <CardDescription className="text-xs text-[#94A3B8]">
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
              <CardTitle className="flex items-center gap-2 text-base text-[#F8FAFC]">
                <Sparkles className="h-4 w-4 text-[#38BDF8]" />
                AI Coach &amp; Mock
              </CardTitle>
              <CardDescription className="text-xs text-[#94A3B8]">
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
              <CardTitle className="flex items-center gap-2 text-base text-[#F8FAFC]">
                <Layers className="h-4 w-4 text-indigo-300" />
                Career Domains
              </CardTitle>
              <CardDescription className="text-xs text-[#94A3B8]">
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
              <CardTitle className="flex items-center gap-2 text-base text-[#F8FAFC]">
                <Map className="h-4 w-4 text-indigo-300" />
                Smart Roadmaps
              </CardTitle>
              <CardDescription className="text-xs text-[#94A3B8]">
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
              <CardTitle className="flex items-center gap-2 text-base text-[#F8FAFC]">
                <Flame className="h-4 w-4 text-[#F59E0B]" />
                Daily Productivity
              </CardTitle>
              <CardDescription className="text-xs text-[#94A3B8]">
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
              <CardTitle className="flex items-center gap-2 text-base text-[#F8FAFC]">
                <Briefcase className="h-4 w-4 text-[#38BDF8]" />
                Job Application Tracker
              </CardTitle>
              <CardDescription className="text-xs text-[#94A3B8]">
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
              <CardTitle className="flex items-center gap-2 text-base text-[#F8FAFC]">
                <Bell className="h-4 w-4 text-[#F59E0B]" />
                Alerts &amp; Notifications
              </CardTitle>
              <CardDescription className="text-xs text-[#94A3B8]">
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
              <CardTitle className="flex items-center gap-2 text-base text-[#F8FAFC]">
                <Archive className="h-4 w-4 text-indigo-300" />
                Completed Vault
              </CardTitle>
              <CardDescription className="text-xs text-[#94A3B8]">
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
            <CardTitle className="text-[#F8FAFC]">Student Profile Summary</CardTitle>
            <CardDescription className="text-[#94A3B8]">
              Live profile data loaded from PostgreSQL via authenticated API.
            </CardDescription>
          </CardHeader>
          <CardContent className="grid gap-4 text-sm sm:grid-cols-2">
            <div>
              <p className="text-xs text-[#94A3B8]">Target Role</p>
              <p className="font-medium text-[#F8FAFC]">{profileQuery.data.targetRole || 'Not set yet'}</p>
            </div>
            <div>
              <p className="text-xs text-[#94A3B8]">Experience Level</p>
              <Badge variant="secondary" className="mt-0.5">
                {profileQuery.data.experienceLevel}
              </Badge>
            </div>
            <div>
              <p className="text-xs text-[#94A3B8]">College / Institution</p>
              <p className="font-medium text-[#F8FAFC]">{profileQuery.data.collegeName || 'Not set yet'}</p>
            </div>
            <div>
              <p className="text-xs text-[#94A3B8]">Degree &amp; Graduation</p>
              <p className="font-medium text-[#F8FAFC]">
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
