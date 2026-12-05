import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Bell, Check, CheckCheck, Settings2 } from 'lucide-react';
import { notificationsApi } from '@/features/notifications/notificationsApi';
import { ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import type { NotificationPreferencesDto } from '@/types/api';

export function NotificationsPage() {
  const queryClient = useQueryClient();
  const [unreadOnly, setUnreadOnly] = useState(false);

  const feedQuery = useQuery({
    queryKey: ['notifications', 'list', unreadOnly],
    queryFn: () => notificationsApi.list({ unreadOnly, page: 0, size: 30 }),
  });

  const prefsQuery = useQuery({
    queryKey: ['notifications', 'preferences'],
    queryFn: notificationsApi.getPreferences,
  });

  const invalidateNotifs = async () => {
    await queryClient.invalidateQueries({ queryKey: ['notifications'] });
  };

  const markReadMutation = useMutation({
    mutationFn: (id: string) => notificationsApi.markRead(id),
    onSuccess: invalidateNotifs,
  });

  const markAllMutation = useMutation({
    mutationFn: notificationsApi.markAllRead,
    onSuccess: invalidateNotifs,
  });

  const updatePrefsMutation = useMutation({
    mutationFn: (body: NotificationPreferencesDto) => notificationsApi.updatePreferences(body),
    onSuccess: invalidateNotifs,
  });

  if (feedQuery.isLoading) {
    return <LoadingState message="Loading notifications..." />;
  }

  if (feedQuery.isError) {
    return (
      <ErrorState
        error={feedQuery.error}
        fallbackMessage="Could not load notifications."
        onRetry={() => feedQuery.refetch()}
      />
    );
  }

  const unreadCount = feedQuery.data?.unreadCount ?? 0;
  const items = feedQuery.data?.page.content ?? [];
  const prefs = prefsQuery.data;

  const prefRows: { key: keyof NotificationPreferencesDto; label: string; description: string }[] = [
    { key: 'inAppEnabled', label: 'Enable In-App Notifications', description: 'Master toggle for all workspace alerts' },
    { key: 'applicationRemindersEnabled', label: 'Application Milestones', description: 'Alerts when reaching Interview or Offer stages' },
    { key: 'streakRemindersEnabled', label: 'Streak Reminders', description: 'Daily study consistency nudges' },
    { key: 'milestoneAlertsEnabled', label: 'Topic & Readiness Milestones', description: 'Alerts on syllabus unlocks and achievements' },
    { key: 'syllabusUpdatesEnabled', label: 'Curriculum Updates', description: 'Published syllabus version announcements' },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
            <Bell className="h-6 w-6 text-primary" />
            Notification Center
          </h1>
          <p className="text-sm text-muted-foreground">
            Track real-time interview milestones, readiness alerts, and delivery preferences.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button
            type="button"
            size="sm"
            variant={unreadOnly ? 'default' : 'outline'}
            onClick={() => setUnreadOnly((v) => !v)}
          >
            {unreadOnly ? 'Showing Unread Only' : 'Show Unread Only'}
          </Button>
          {unreadCount > 0 && (
            <Button
              type="button"
              size="sm"
              variant="outline"
              disabled={markAllMutation.isPending}
              onClick={() => markAllMutation.mutate()}
            >
              <CheckCheck className="h-4 w-4" />
              Mark All Read ({unreadCount})
            </Button>
          )}
        </div>
      </div>

      <div className="grid gap-6 lg:grid-cols-[1fr_320px]">
        <Card>
          <CardHeader className="pb-3">
            <div className="flex items-center justify-between">
              <CardTitle className="text-base">Recent Alerts</CardTitle>
              <Badge variant={unreadCount > 0 ? 'default' : 'secondary'}>
                {unreadCount} unread
              </Badge>
            </div>
          </CardHeader>
          <CardContent className="space-y-2.5">
            {items.length === 0 ? (
              <p className="rounded border border-dashed p-6 text-center text-xs text-muted-foreground">
                No notifications to display.
              </p>
            ) : (
              items.map((n) => (
                <div
                  key={n.id}
                  className={`flex flex-wrap items-start justify-between gap-3 rounded-md border p-3 text-xs ${
                    n.read ? 'bg-card opacity-75' : 'border-primary/30 bg-primary/5'
                  }`}
                >
                  <div className="min-w-0 flex-1 space-y-1">
                    <div className="flex items-center gap-2">
                      <span className="font-semibold text-sm text-foreground">{n.title}</span>
                      <Badge variant="outline" className="text-[10px]">
                        {n.type}
                      </Badge>
                    </div>
                    <p className="text-muted-foreground">{n.message}</p>
                    <div className="flex items-center gap-3 text-[11px] text-muted-foreground">
                      <span>{new Date(n.createdAt).toLocaleString()}</span>
                      {n.actionUrl && (
                        <Link to={n.actionUrl} className="font-medium text-primary hover:underline">
                          Open &rarr;
                        </Link>
                      )}
                    </div>
                  </div>
                  {!n.read && (
                    <Button
                      type="button"
                      size="sm"
                      variant="outline"
                      disabled={markReadMutation.isPending}
                      onClick={() => markReadMutation.mutate(n.id)}
                    >
                      <Check className="h-3.5 w-3.5" />
                      Mark Read
                    </Button>
                  )}
                </div>
              ))
            )}
          </CardContent>
        </Card>

        <Card className="h-fit">
          <CardHeader className="pb-3">
            <CardTitle className="flex items-center gap-2 text-base">
              <Settings2 className="h-4 w-4 text-primary" />
              Preferences
            </CardTitle>
            <CardDescription className="text-xs">Control which workspace alerts are created.</CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            {prefs &&
              prefRows.map((row) => (
                <label
                  key={row.key}
                  className="flex cursor-pointer items-start justify-between gap-3 rounded border p-2.5 text-xs hover:bg-muted/40"
                >
                  <div>
                    <p className="font-medium text-foreground">{row.label}</p>
                    <p className="text-[11px] text-muted-foreground">{row.description}</p>
                  </div>
                  <input
                    type="checkbox"
                    aria-label={row.label}
                    checked={prefs[row.key]}
                    disabled={updatePrefsMutation.isPending}
                    onChange={(e) =>
                      updatePrefsMutation.mutate({
                        ...prefs,
                        [row.key]: e.target.checked,
                      })
                    }
                  />
                </label>
              ))}
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
