import { useQuery } from '@tanstack/react-query';
import { ShieldCheck } from 'lucide-react';
import { adminApi } from '@/features/profile/profileApi';
import { ApiClientError } from '@/lib/apiClient';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';

export function AdminStatusPage() {
  const statusQuery = useQuery({
    queryKey: ['admin', 'status'],
    queryFn: adminApi.getStatus,
    retry: false,
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">Admin Authorization Guard</h1>
        <p className="text-sm text-muted-foreground">
          Phase 1 RBAC boundary verification for ROLE_ADMIN accounts.
        </p>
      </div>

      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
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
            <div className="space-y-2 text-sm">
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
    </div>
  );
}
