import { useQuery } from '@tanstack/react-query';
import { BarChart3, ShieldCheck, Sparkles, Users } from 'lucide-react';
import { adminApi } from '@/features/profile/profileApi';
import { adminPlatformApi } from '@/features/admin/adminPlatformApi';
import { ApiClientError } from '@/lib/apiClient';
import { APPLICATION_STAGE_LABELS, APPLICATION_STAGES } from '@/features/applications/applicationSchemas';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';

export function AdminStatusPage() {
  const statusQuery = useQuery({
    queryKey: ['admin', 'status'],
    queryFn: adminApi.getStatus,
    retry: false,
  });

  const analyticsQuery = useQuery({
    queryKey: ['admin', 'platform-analytics'],
    queryFn: adminPlatformApi.getPlatformAnalytics,
    retry: false,
  });

  const stats = analyticsQuery.data;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">Admin Overview &amp; Platform Analytics</h1>
        <p className="text-sm text-muted-foreground">
          RBAC verification boundary and live platform-wide PostgreSQL metrics.
        </p>
      </div>

      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="flex items-center gap-2 text-base">
            <ShieldCheck className="h-5 w-5 text-primary" />
            Protected Admin Endpoint Check
          </CardTitle>
          <CardDescription>Calls GET /api/v1/admin/status with ROLE_ADMIN guard.</CardDescription>
        </CardHeader>
        <CardContent>
          {statusQuery.isLoading && <p className="text-sm text-muted-foreground">Checking authorization...</p>}
          {statusQuery.isError && (
            <Alert variant="destructive">
              {statusQuery.error instanceof ApiClientError
                ? statusQuery.error.message
                : 'Failed to verify admin status.'}
            </Alert>
          )}
          {statusQuery.data && (
            <div className="flex flex-wrap items-center gap-3 text-sm">
              <div className="flex items-center gap-2">
                <span>Status:</span>
                <Badge variant="success">{statusQuery.data.status}</Badge>
              </div>
              <p className="text-xs text-muted-foreground">
                Verified Admin ID: {statusQuery.data.adminUserId}
              </p>
            </div>
          )}
        </CardContent>
      </Card>

      {stats && (
        <div className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Card>
              <CardHeader className="pb-2">
                <CardDescription>Total Students</CardDescription>
                <CardTitle className="flex items-center gap-2 font-mono text-2xl">
                  <Users className="h-5 w-5 text-primary" />
                  {stats.totalStudents}
                </CardTitle>
              </CardHeader>
              <CardContent className="text-xs text-muted-foreground">
                Active: {stats.activeStudents} · Verified: {stats.verifiedStudents} · Active Streaks:{' '}
                {stats.studentsWithActiveStreak}
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="pb-2">
                <CardDescription>Canonical Curriculum</CardDescription>
                <CardTitle className="font-mono text-2xl">{stats.totalTopics} topics</CardTitle>
              </CardHeader>
              <CardContent className="text-xs text-muted-foreground">
                Domains: {stats.totalDomains} · Subtopics: {stats.totalSubtopics} · Published:{' '}
                {stats.publishedSyllabusVersions}
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="pb-2">
                <CardDescription>AI Requests &amp; Tokens</CardDescription>
                <CardTitle className="flex items-center gap-2 font-mono text-2xl">
                  <Sparkles className="h-5 w-5 text-primary" />
                  {stats.totalAiRequests}
                </CardTitle>
              </CardHeader>
              <CardContent className="text-xs text-muted-foreground">
                Error/Limit Rate: {stats.aiErrorRatePercent.toFixed(1)}% ({stats.failedOrLimitedAiRequests}) · Tokens:{' '}
                {stats.totalAiTokens.toLocaleString()}
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="pb-2">
                <CardDescription>Resumes &amp; Applications</CardDescription>
                <CardTitle className="font-mono text-2xl">{stats.totalApplications} apps</CardTitle>
              </CardHeader>
              <CardContent className="text-xs text-muted-foreground">
                Uploaded Resumes: {stats.totalResumes} · Avg ATS:{' '}
                {stats.averageAtsScore !== null ? `${stats.averageAtsScore}/100` : 'N/A'}
              </CardContent>
            </Card>
          </div>

          <div className="grid gap-4 lg:grid-cols-2">
            <Card>
              <CardHeader className="pb-3">
                <CardTitle className="flex items-center gap-2 text-base">
                  <BarChart3 className="h-4 w-4 text-primary" />
                  Domain Enrollment Breakdown
                </CardTitle>
              </CardHeader>
              <CardContent className="space-y-2.5 text-xs">
                {stats.domainEnrollments.map((d) => {
                  const pct =
                    stats.totalStudents > 0 ? Math.round((d.enrolledCount / stats.totalStudents) * 100) : 0;
                  return (
                    <div key={d.domainId} className="space-y-1">
                      <div className="flex items-center justify-between">
                        <span className="font-medium">
                          {d.domainName} {d.mandatory ? '(Mandatory)' : ''}
                        </span>
                        <span className="font-mono text-muted-foreground">
                          {d.enrolledCount} ({pct}%)
                        </span>
                      </div>
                      <div className="h-2 w-full overflow-hidden rounded bg-muted">
                        <div className="h-full bg-primary" style={{ width: `${pct}%` }} />
                      </div>
                    </div>
                  );
                })}
              </CardContent>
            </Card>

            <Card>
              <CardHeader className="pb-3">
                <CardTitle className="text-base">Platform Job Application Funnel</CardTitle>
              </CardHeader>
              <CardContent className="grid grid-cols-2 gap-2 sm:grid-cols-3">
                {APPLICATION_STAGES.map((stage) => (
                  <div key={stage} className="rounded-md border bg-muted/30 px-3 py-2">
                    <p className="text-[11px] text-muted-foreground">{APPLICATION_STAGE_LABELS[stage]}</p>
                    <p className="mt-0.5 font-mono text-lg font-bold">
                      {stats.applicationFunnel[stage] ?? 0}
                    </p>
                  </div>
                ))}
              </CardContent>
            </Card>
          </div>

          {stats.aiFeatureUsage.length > 0 && (
            <Card>
              <CardHeader className="pb-3">
                <CardTitle className="text-base">AI Usage Breakdown by Feature</CardTitle>
              </CardHeader>
              <CardContent className="grid gap-2 sm:grid-cols-2 lg:grid-cols-4">
                {stats.aiFeatureUsage.map((f) => (
                  <div key={f.featureKey} className="rounded border p-2.5 text-xs">
                    <p className="font-semibold">{f.featureKey}</p>
                    <p className="mt-1 text-muted-foreground">
                      Total: {f.totalCalls} · Success: {f.successCalls} · Issues: {f.errorOrLimitedCalls}
                    </p>
                    <p className="text-[11px] text-muted-foreground">
                      Tokens: {f.totalTokens.toLocaleString()}
                    </p>
                  </div>
                ))}
              </CardContent>
            </Card>
          )}
        </div>
      )}
    </div>
  );
}
