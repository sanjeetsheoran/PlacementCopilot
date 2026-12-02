import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Archive, ArrowRight, CheckCircle2, Clock, Layers, MailWarning, Map, UserCog } from 'lucide-react';
import { useAuth } from '@/features/auth/AuthContext';
import { profileApi } from '@/features/profile/profileApi';
import { roadmapApi } from '@/features/roadmap/roadmapApi';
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

  const readinessQuery = useQuery({
    queryKey: ['progress', 'readiness'],
    queryFn: roadmapApi.getReadiness,
    enabled: !isAdmin,
    retry: 1,
  });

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

      {!isAdmin && readinessQuery.data && (
        <Card>
          <CardHeader className="pb-3">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <CardDescription>Overall Curriculum Readiness</CardDescription>
                <CardTitle className="mt-1 font-mono text-2xl">
                  {readinessQuery.data.overallReadinessPercent.toFixed(1)}%
                </CardTitle>
              </div>
              <Button asChild size="sm" variant="outline">
                <Link to="/app/roadmap">
                  Continue Roadmap
                  <ArrowRight className="h-3.5 w-3.5" />
                </Link>
              </Button>
            </div>
          </CardHeader>
          <CardContent className="space-y-2 pt-0">
            <ProgressBar value={readinessQuery.data.overallReadinessPercent} label="Overall readiness" />
            <p className="text-xs text-muted-foreground">{readinessQuery.data.disclaimer}</p>
          </CardContent>
        </Card>
      )}

      {!isAdmin && (
        <div className="grid gap-4 sm:grid-cols-3">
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
