import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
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

export function WorkspaceHomePage() {
  const { user, isAdmin } = useAuth();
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
  const trendPoints = trendQuery.data?.points ?? [];
  const maxTrendMinutes = Math.max(1, ...trendPoints.map((p) => p.studyMinutes));
  const totalTrendMinutes = trendPoints.reduce((acc, p) => acc + p.studyMinutes, 0);
  const totalTrendGoals = trendPoints.reduce((acc, p) => acc + p.goalsCompleted, 0);
  const totalTrendApps = trendPoints.reduce((acc, p) => acc + p.applicationsCreated, 0);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">Welcome, {user?.fullName}</h1>
          <p className="text-sm text-muted-foreground">
            Domain Selection, Canonical Syllabus &amp; Smart Roadmap Workspace
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button asChild>
            <Link to="/app/roadmap">
              <Map className="h-4 w-4" />
              My Roadmaps
            </Link>
          </Button>
          <Button asChild variant="outline">
            <Link to="/app/profile">
              <UserCog className="h-4 w-4" />
              Edit Profile &amp; Security
            </Link>
          </Button>
        </div>
      </div>

      <div className="grid gap-4 md:grid-cols-3">
        <Card>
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

        <Card>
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

        <Card>
          <CardHeader className="pb-2">
            <CardDescription>Daily Study Target</CardDescription>
            <CardTitle className="flex items-center gap-2 text-base">
              <Clock className="h-4 w-4 text-primary" />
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
          <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-4">
            <Card>
              <CardHeader className="pb-2">
                <CardDescription>Overall Readiness</CardDescription>
                <CardTitle className="font-mono text-2xl">
                  {overview.readiness.overallReadinessPercent.toFixed(1)}%
                </CardTitle>
              </CardHeader>
              <CardContent className="space-y-2 pt-0">
                <ProgressBar value={overview.readiness.overallReadinessPercent} label="Overall readiness" />
                <p className="text-[11px] text-muted-foreground">
                  {overview.readiness.tracks.length} enrolled domain(s)
                </p>
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="pb-2">
                <CardDescription>Study Streak &amp; Today</CardDescription>
                <CardTitle className="flex items-center gap-2 text-2xl">
                  <Flame className="h-5 w-5 text-amber-500" />
                  <span>{overview.currentStreak}d</span>
                  <Badge variant={overview.studiedToday ? 'success' : 'secondary'}>
                    {overview.studiedToday ? 'Active' : 'Pending'}
                  </Badge>
                </CardTitle>
              </CardHeader>
              <CardContent className="space-y-1 pt-0 text-xs text-muted-foreground">
                <p>Today: {overview.todayMinutes} min · Longest: {overview.longestStreak}d</p>
                <p>
                  Core goals: {overview.todayCoreGoalsCompleted}/{overview.todayCoreGoalsTotal}
                </p>
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="pb-2">
                <CardDescription>7-Day Study Velocity</CardDescription>
                <CardTitle className="font-mono text-2xl">{overview.weeklyStudyMinutes} min</CardTitle>
              </CardHeader>
              <CardContent className="space-y-1 pt-0 text-xs text-muted-foreground">
                <p>Daily avg: {overview.weeklyDailyAverageMinutes.toFixed(0)} min/day</p>
                <p>Active study days: {overview.weeklyActiveDays} / 7</p>
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="pb-2">
                <CardDescription>Prep &amp; Pipeline Signals</CardDescription>
                <CardTitle className="font-mono text-2xl">
                  {overview.totalApplications} apps
                </CardTitle>
              </CardHeader>
              <CardContent className="space-y-1 pt-0 text-xs text-muted-foreground">
                <p>
                  Latest ATS:{' '}
                  {overview.latestAtsScore !== null ? `${overview.latestAtsScore}/100` : 'No scan yet'}
                </p>
                <p>
                  AI Mock Avg:{' '}
                  {overview.averageEvaluationScore !== null
                    ? `${overview.averageEvaluationScore.toFixed(1)}/100`
                    : 'No evals yet'}
                  {` · Unread alerts: ${overview.unreadNotifications}`}
                </p>
              </CardContent>
            </Card>
          </div>

          <div className="grid gap-4 lg:grid-cols-2">
            <Card>
              <CardHeader className="pb-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <CardTitle className="flex items-center gap-2 text-base">
                      <Briefcase className="h-4 w-4 text-primary" />
                      Application Pipeline Funnel
                    </CardTitle>
                    <CardDescription className="text-xs">
                      Live stage breakdown from PostgreSQL job_applications
                    </CardDescription>
                  </div>
                  <Button asChild size="sm" variant="outline">
                    <Link to="/app/applications">
                      Open Kanban
                      <ArrowRight className="h-3.5 w-3.5" />
                    </Link>
                  </Button>
                </div>
              </CardHeader>
              <CardContent className="grid grid-cols-2 gap-2 sm:grid-cols-3">
                {APPLICATION_STAGES.map((stage) => (
                  <div
                    key={stage}
                    className="rounded-md border border-border bg-muted/30 px-3 py-2"
                  >
                    <p className="text-[11px] font-medium text-muted-foreground">
                      {APPLICATION_STAGE_LABELS[stage]}
                    </p>
                    <p className="mt-0.5 font-mono text-lg font-bold">
                      {overview.applicationFunnel[stage] ?? 0}
                    </p>
                  </div>
                ))}
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="pb-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <CardTitle className="flex items-center gap-2 text-base">
                      <TrendingUp className="h-4 w-4 text-primary" />
                      30-Day Activity Trend
                    </CardTitle>
                    <CardDescription className="text-xs">
                      {trendQuery.data
                        ? `${totalTrendMinutes} min studied · ${totalTrendGoals} goals · ${totalTrendApps} apps`
                        : 'Loading 30-day history...'}
                    </CardDescription>
                  </div>
                  <Button asChild size="sm" variant="outline">
                    <Link to="/app/productivity">
                      Log Study
                      <ArrowRight className="h-3.5 w-3.5" />
                    </Link>
                  </Button>
                </div>
              </CardHeader>
              <CardContent>
                {trendPoints.length > 0 ? (
                  <div className="space-y-2">
                    <div
                      className="flex h-24 items-end gap-1 rounded-md border border-border bg-muted/20 p-2"
                      aria-label="30-day study minutes trend chart"
                    >
                      {trendPoints.map((pt) => {
                        const heightPct =
                          pt.studyMinutes > 0
                            ? Math.max(10, Math.round((pt.studyMinutes / maxTrendMinutes) * 100))
                            : 4;
                        return (
                          <div
                            key={pt.date}
                            className="flex flex-1 flex-col items-center justify-end"
                            title={`${pt.date}: ${pt.studyMinutes}m, ${pt.goalsCompleted} goals, ${pt.applicationsCreated} apps`}
                          >
                            <div
                              className={`w-full rounded-t ${
                                pt.studyMinutes > 0 ? 'bg-primary' : 'bg-muted'
                              }`}
                              style={{ height: `${heightPct}%` }}
                            />
                          </div>
                        );
                      })}
                    </div>
                    <div className="flex justify-between text-[10px] text-muted-foreground">
                      <span>{trendPoints[0]?.date}</span>
                      <span>{trendPoints[trendPoints.length - 1]?.date}</span>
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
              <CardContent className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
                {overview.nextRecommendedTopics.slice(0, 3).map((topic) => (
                  <Link
                    key={topic.topicId}
                    to={`/app/roadmap/topics/${topic.topicId}`}
                    className="rounded-md border border-border p-3 transition-colors hover:bg-muted/40"
                  >
                    <p className="text-xs font-medium text-primary">{topic.primaryDomainName}</p>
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
          <Card>
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <FileText className="h-4 w-4 text-primary" />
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

          <Card>
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <Sparkles className="h-4 w-4 text-primary" />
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

          <Card>
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <Layers className="h-4 w-4 text-primary" />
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

          <Card>
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <Map className="h-4 w-4 text-primary" />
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

          <Card>
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <Flame className="h-4 w-4 text-primary" />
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

          <Card>
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <Briefcase className="h-4 w-4 text-primary" />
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

          <Card>
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <Bell className="h-4 w-4 text-primary" />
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

          <Card>
            <CardHeader className="pb-2">
              <CardTitle className="flex items-center gap-2 text-base">
                <Archive className="h-4 w-4 text-primary" />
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
