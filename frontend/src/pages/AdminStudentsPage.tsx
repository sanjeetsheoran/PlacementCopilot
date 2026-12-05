import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Eye, Search, ShieldAlert, ShieldCheck, Users, X } from 'lucide-react';
import { adminPlatformApi } from '@/features/admin/adminPlatformApi';
import { ApiClientError } from '@/lib/apiClient';
import { EmptyState, ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Select } from '@/components/ui/form-controls';
import { Label } from '@/components/ui/label';
import type { AdminStudentSummaryDto } from '@/types/api';

export function AdminStudentsPage() {
  const queryClient = useQueryClient();
  const [search, setSearch] = useState('');
  const [activeFilter, setActiveFilter] = useState<'' | 'true' | 'false'>('');
  const [page, setPage] = useState(0);
  const [selectedStudentId, setSelectedStudentId] = useState<string | null>(null);
  const [statusTarget, setStatusTarget] = useState<AdminStudentSummaryDto | null>(null);
  const [reason, setReason] = useState('');
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const studentsQuery = useQuery({
    queryKey: ['admin', 'students', search, activeFilter, page],
    queryFn: () => adminPlatformApi.listStudents({ search, active: activeFilter, page, size: 15 }),
  });

  const detailQuery = useQuery({
    queryKey: ['admin', 'student-detail', selectedStudentId],
    queryFn: () => adminPlatformApi.getStudentDetail(selectedStudentId!),
    enabled: Boolean(selectedStudentId),
  });

  const statusMutation = useMutation({
    mutationFn: ({ userId, active, why }: { userId: string; active: boolean; why: string }) =>
      adminPlatformApi.updateStudentStatus(userId, { active, reason: why }),
    onSuccess: async (updated) => {
      setErrorMsg(null);
      setFeedback(
        `Student ${updated.email} is now ${updated.active ? 'ACTIVE' : 'INACTIVE'} (audit log recorded).`
      );
      setStatusTarget(null);
      setReason('');
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['admin', 'students'] }),
        queryClient.invalidateQueries({ queryKey: ['admin', 'student-detail', updated.userId] }),
        queryClient.invalidateQueries({ queryKey: ['admin', 'audit-logs'] }),
        queryClient.invalidateQueries({ queryKey: ['admin', 'platform-analytics'] }),
      ]);
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to update student status.');
    },
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
          <Users className="h-6 w-6 text-primary" />
          Student Directory &amp; Access Control
        </h1>
        <p className="text-sm text-muted-foreground">
          Inspect student readiness, streaks, and manage account status (private chats and resume blobs stay isolated).
        </p>
      </div>

      {feedback && <Alert variant="success">{feedback}</Alert>}
      {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

      <Card>
        <CardHeader className="pb-3">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <CardTitle className="text-base">Registered Students</CardTitle>
              <CardDescription className="text-xs">
                Filter by name, email, or account status.
              </CardDescription>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative">
                <Search className="pointer-events-none absolute left-2.5 top-2.5 h-3.5 w-3.5 text-muted-foreground" />
                <Input
                  value={search}
                  onChange={(e) => {
                    setSearch(e.target.value);
                    setPage(0);
                  }}
                  placeholder="Search name or email..."
                  aria-label="Search students"
                  className="h-8 w-56 pl-8 text-xs"
                />
              </div>
              <Select
                aria-label="Filter by status"
                value={activeFilter}
                onChange={(e) => {
                  setActiveFilter(e.target.value as '' | 'true' | 'false');
                  setPage(0);
                }}
                className="h-8 text-xs"
              >
                <option value="">All Statuses</option>
                <option value="true">Active Only</option>
                <option value="false">Inactive Only</option>
              </Select>
            </div>
          </div>
        </CardHeader>
        <CardContent>
          {studentsQuery.isLoading && <LoadingState message="Loading student directory..." />}
          {studentsQuery.isError && (
            <ErrorState error={studentsQuery.error} onRetry={() => studentsQuery.refetch()} />
          )}

          {studentsQuery.data && studentsQuery.data.content.length === 0 && (
            <EmptyState
              title="No matching students"
              description="Adjust your search query or status filter."
            />
          )}

          {studentsQuery.data && studentsQuery.data.content.length > 0 && (
            <div className="space-y-3">
              <div className="divide-y rounded-md border">
                {studentsQuery.data.content.map((s) => (
                  <div
                    key={s.userId}
                    className="flex flex-wrap items-center justify-between gap-3 p-3 text-xs"
                  >
                    <div className="space-y-0.5">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="text-sm font-semibold text-foreground">{s.fullName}</span>
                        <Badge variant={s.active ? 'success' : 'destructive'}>
                          {s.active ? 'Active' : 'Inactive'}
                        </Badge>
                        {s.emailVerified && <Badge variant="outline">Verified</Badge>}
                      </div>
                      <p className="text-muted-foreground">
                        {s.email} · {s.collegeName || 'College N/A'} · Target: {s.targetRole || 'Unset'}
                      </p>
                      <p className="text-[11px] text-muted-foreground">
                        Readiness: <span className="font-mono font-semibold">{s.overallReadinessPercent.toFixed(1)}%</span> ·
                        Streak: {s.currentStreak}d (best {s.longestStreak}d) · Tracks: {s.enrolledDomainsCount} · Apps:{' '}
                        {s.applicationsCount}
                      </p>
                    </div>
                    <div className="flex flex-wrap items-center gap-2">
                      <Button
                        type="button"
                        size="sm"
                        variant="outline"
                        onClick={() => setSelectedStudentId(s.userId)}
                      >
                        <Eye className="h-3.5 w-3.5" />
                        Inspect
                      </Button>
                      <Button
                        type="button"
                        size="sm"
                        variant={s.active ? 'destructive' : 'default'}
                        onClick={() => {
                          setStatusTarget(s);
                          setReason(s.active ? 'Administrative suspension' : 'Administrative reactivation');
                        }}
                      >
                        {s.active ? <ShieldAlert className="h-3.5 w-3.5" /> : <ShieldCheck className="h-3.5 w-3.5" />}
                        {s.active ? 'Deactivate' : 'Activate'}
                      </Button>
                    </div>
                  </div>
                ))}
              </div>

              {studentsQuery.data.totalPages > 1 && (
                <div className="flex items-center justify-between pt-1 text-xs">
                  <span>
                    Page {studentsQuery.data.page + 1} of {studentsQuery.data.totalPages} (
                    {studentsQuery.data.totalElements} students)
                  </span>
                  <div className="flex gap-2">
                    <Button
                      type="button"
                      size="sm"
                      variant="outline"
                      disabled={page === 0}
                      onClick={() => setPage((p) => Math.max(0, p - 1))}
                    >
                      Previous
                    </Button>
                    <Button
                      type="button"
                      size="sm"
                      variant="outline"
                      disabled={studentsQuery.data.last}
                      onClick={() => setPage((p) => p + 1)}
                    >
                      Next
                    </Button>
                  </div>
                </div>
              )}
            </div>
          )}
        </CardContent>
      </Card>

      {/* Status Confirmation Modal */}
      {statusTarget && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
          role="dialog"
          aria-modal="true"
          aria-label="Update Student Status"
        >
          <Card className="w-full max-w-md">
            <CardHeader className="flex flex-row items-center justify-between pb-3">
              <div>
                <CardTitle className="text-base">
                  {statusTarget.active ? 'Deactivate' : 'Activate'} {statusTarget.fullName}
                </CardTitle>
                <CardDescription className="text-xs">{statusTarget.email}</CardDescription>
              </div>
              <Button type="button" size="icon" variant="ghost" onClick={() => setStatusTarget(null)}>
                <X className="h-4 w-4" />
              </Button>
            </CardHeader>
            <CardContent className="space-y-3">
              <div className="space-y-1">
                <Label htmlFor="status-reason">Audit Reason</Label>
                <Input
                  id="status-reason"
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  placeholder="Enter reason recorded in audit_logs..."
                />
              </div>
              <div className="flex justify-end gap-2">
                <Button type="button" variant="outline" onClick={() => setStatusTarget(null)}>
                  Cancel
                </Button>
                <Button
                  type="button"
                  variant={statusTarget.active ? 'destructive' : 'default'}
                  disabled={statusMutation.isPending || !reason.trim()}
                  onClick={() =>
                    statusMutation.mutate({
                      userId: statusTarget.userId,
                      active: !statusTarget.active,
                      why: reason.trim(),
                    })
                  }
                >
                  Confirm {statusTarget.active ? 'Deactivation' : 'Activation'}
                </Button>
              </div>
            </CardContent>
          </Card>
        </div>
      )}

      {/* Student Detail Drawer */}
      {selectedStudentId && (
        <div
          className="fixed inset-0 z-50 flex justify-end bg-black/40"
          role="dialog"
          aria-modal="true"
          aria-label="Student Progress Detail"
        >
          <div className="h-full w-full max-w-lg overflow-y-auto border-l bg-background p-6 shadow-xl">
            <div className="flex items-center justify-between border-b pb-3">
              <h2 className="text-lg font-semibold">Student Summary</h2>
              <Button type="button" size="icon" variant="ghost" onClick={() => setSelectedStudentId(null)}>
                <X className="h-4 w-4" />
              </Button>
            </div>
            {detailQuery.isLoading ? (
              <LoadingState message="Loading student readiness & streaks..." />
            ) : detailQuery.isError ? (
              <ErrorState error={detailQuery.error} />
            ) : detailQuery.data ? (
              <div className="mt-4 space-y-4 text-xs">
                <div>
                  <p className="text-base font-bold">{detailQuery.data.fullName}</p>
                  <p className="text-muted-foreground">{detailQuery.data.email}</p>
                  <div className="mt-2 flex flex-wrap gap-2">
                    <Badge variant={detailQuery.data.active ? 'success' : 'destructive'}>
                      {detailQuery.data.active ? 'Active' : 'Inactive'}
                    </Badge>
                    <Badge variant="outline">{detailQuery.data.experienceLevel}</Badge>
                    <Badge variant="secondary">
                      Readiness: {detailQuery.data.overallReadinessPercent.toFixed(1)}%
                    </Badge>
                  </div>
                </div>

                <div className="grid grid-cols-2 gap-2 rounded border p-3">
                  <div>
                    <p className="text-muted-foreground">Current / Best Streak</p>
                    <p className="font-semibold">
                      {detailQuery.data.currentStreak}d / {detailQuery.data.longestStreak}d
                    </p>
                  </div>
                  <div>
                    <p className="text-muted-foreground">7d Study Minutes</p>
                    <p className="font-semibold">{detailQuery.data.weeklyStudyMinutes} min</p>
                  </div>
                  <div>
                    <p className="text-muted-foreground">Resumes Uploaded</p>
                    <p className="font-semibold">{detailQuery.data.totalResumes}</p>
                  </div>
                  <div>
                    <p className="text-muted-foreground">Timezone</p>
                    <p className="font-semibold">{detailQuery.data.timezone}</p>
                  </div>
                </div>

                <div className="space-y-2">
                  <p className="font-semibold">Enrolled Domain Readiness</p>
                  {detailQuery.data.tracks.map((tr) => (
                    <div key={tr.domainId} className="flex items-center justify-between rounded border px-3 py-2">
                      <span>{tr.domainName}</span>
                      <span className="font-mono font-semibold">
                        {tr.readinessPercent.toFixed(1)}% ({tr.completedTopics}/{tr.totalTopics})
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            ) : null}
          </div>
        </div>
      )}
    </div>
  );
}
