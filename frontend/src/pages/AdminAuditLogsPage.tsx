import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { ChevronDown, ChevronRight, History } from 'lucide-react';
import { adminSyllabusApi } from '@/features/admin/adminSyllabusApi';
import { EmptyState, ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';

function formatJson(raw: string | null): string {
  if (!raw) return 'null';
  try {
    return JSON.stringify(JSON.parse(raw), null, 2);
  } catch {
    return raw;
  }
}

export function AdminAuditLogsPage() {
  const [page, setPage] = useState(0);
  const [actionFilter, setActionFilter] = useState('');
  const [entityFilter, setEntityFilter] = useState('');
  const [expandedId, setExpandedId] = useState<string | null>(null);

  const logsQuery = useQuery({
    queryKey: ['admin', 'audit-logs', page, actionFilter, entityFilter],
    queryFn: () =>
      adminSyllabusApi.listAuditLogs(page, 15, {
        action: actionFilter || undefined,
        entityType: entityFilter || undefined,
      }),
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
            <History className="h-6 w-6 text-primary" />
            Admin Audit Logs
          </h1>
          <p className="text-sm text-muted-foreground">
            Immutable trail of all student, domain, syllabus, prerequisite, AI config, and RAG mutations.
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          <Input
            value={actionFilter}
            onChange={(e) => {
              setActionFilter(e.target.value);
              setPage(0);
            }}
            placeholder="Filter action (e.g. UPDATE_AI_CONFIG)"
            aria-label="Filter by action"
            className="h-8 w-56 text-xs"
          />
          <Input
            value={entityFilter}
            onChange={(e) => {
              setEntityFilter(e.target.value);
              setPage(0);
            }}
            placeholder="Filter entity (e.g. USER, TOPIC)"
            aria-label="Filter by entity type"
            className="h-8 w-48 text-xs"
          />
        </div>
      </div>

      {logsQuery.isLoading && <LoadingState message="Loading audit trail..." />}
      {logsQuery.isError && <ErrorState error={logsQuery.error} onRetry={() => logsQuery.refetch()} />}

      {logsQuery.data && logsQuery.data.content.length === 0 && (
        <EmptyState
          title="No audit events found"
          description="Administrative changes to students, domains, topics, AI configs, or versions will appear here."
        />
      )}

      {logsQuery.data && logsQuery.data.content.length > 0 && (
        <Card>
          <CardHeader>
            <CardTitle className="text-base">Recent Events ({logsQuery.data.totalElements})</CardTitle>
          </CardHeader>
          <CardContent className="space-y-3">
            <div className="divide-y">
              {logsQuery.data.content.map((entry) => {
                const isExpanded = expandedId === entry.id;
                return (
                  <div key={entry.id} className="space-y-2 py-3 text-xs">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex flex-wrap items-center gap-2">
                        <Badge variant="default">{entry.action}</Badge>
                        <Badge variant="outline">{entry.entityType}</Badge>
                        <span className="font-medium">{entry.actorEmail}</span>
                        {entry.ipAddress && (
                          <span className="text-[11px] text-muted-foreground">({entry.ipAddress})</span>
                        )}
                      </div>
                      <div className="flex items-center gap-2">
                        <span className="text-muted-foreground">
                          {new Date(entry.createdAt).toLocaleString()}
                        </span>
                        <Button
                          type="button"
                          size="sm"
                          variant="ghost"
                          onClick={() => setExpandedId(isExpanded ? null : entry.id)}
                        >
                          {isExpanded ? (
                            <>
                              <ChevronDown className="h-3.5 w-3.5" />
                              Hide Diff
                            </>
                          ) : (
                            <>
                              <ChevronRight className="h-3.5 w-3.5" />
                              Before / After JSON
                            </>
                          )}
                        </Button>
                      </div>
                    </div>

                    {isExpanded && (
                      <div className="grid gap-2 md:grid-cols-2">
                        <div>
                          <p className="mb-1 text-[11px] font-semibold text-muted-foreground">Before State</p>
                          <pre className="max-h-48 overflow-auto rounded bg-muted p-2 font-mono text-[11px]">
                            {formatJson(entry.beforeState)}
                          </pre>
                        </div>
                        <div>
                          <p className="mb-1 text-[11px] font-semibold text-muted-foreground">After State</p>
                          <pre className="max-h-48 overflow-auto rounded bg-muted p-2 font-mono text-[11px]">
                            {formatJson(entry.afterState)}
                          </pre>
                        </div>
                      </div>
                    )}
                  </div>
                );
              })}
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
