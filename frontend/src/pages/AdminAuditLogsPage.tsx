import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { History } from 'lucide-react';
import { adminSyllabusApi } from '@/features/admin/adminSyllabusApi';
import { EmptyState, ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';

export function AdminAuditLogsPage() {
  const [page, setPage] = useState(0);

  const logsQuery = useQuery({
    queryKey: ['admin', 'audit-logs', page],
    queryFn: () => adminSyllabusApi.listAuditLogs(page, 15),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
          <History className="h-6 w-6 text-primary" />
          Admin Audit Logs
        </h1>
        <p className="text-sm text-muted-foreground">
          Immutable log of all domain, syllabus, prerequisite, and version mutations.
        </p>
      </div>

      {logsQuery.isLoading && <LoadingState message="Loading audit trail..." />}
      {logsQuery.isError && <ErrorState error={logsQuery.error} onRetry={() => logsQuery.refetch()} />}

      {logsQuery.data && logsQuery.data.content.length === 0 && (
        <EmptyState
          title="No audit events yet"
          description="Administrative changes to domains, topics, prerequisites, or versions will appear here."
        />
      )}

      {logsQuery.data && logsQuery.data.content.length > 0 && (
        <Card>
          <CardHeader>
            <CardTitle className="text-base">Recent Events ({logsQuery.data.totalElements})</CardTitle>
          </CardHeader>
          <CardContent className="space-y-3">
            <div className="divide-y">
              {logsQuery.data.content.map((entry) => (
                <div key={entry.id} className="space-y-1 py-3 text-xs">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex flex-wrap items-center gap-2">
                      <Badge variant="default">{entry.action}</Badge>
                      <Badge variant="outline">{entry.entityType}</Badge>
                      <span className="font-medium">{entry.actorEmail}</span>
                    </div>
                    <span className="text-muted-foreground">
                      {new Date(entry.createdAt).toLocaleString()}
                    </span>
                  </div>
                  {entry.afterState && (
                    <pre className="mt-1 max-h-24 overflow-auto rounded bg-muted p-2 font-mono text-[11px]">
                      {entry.afterState}
                    </pre>
                  )}
                </div>
              ))}
            </div>

            {logsQuery.data.totalPages > 1 && (
              <div className="flex items-center justify-between pt-2 text-xs">
                <span>
                  Page {logsQuery.data.page + 1} of {logsQuery.data.totalPages}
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
                    disabled={logsQuery.data.last}
                    onClick={() => setPage((p) => p + 1)}
                  >
                    Next
                  </Button>
                </div>
              </div>
            )}
          </CardContent>
        </Card>
      )}
    </div>
  );
}
