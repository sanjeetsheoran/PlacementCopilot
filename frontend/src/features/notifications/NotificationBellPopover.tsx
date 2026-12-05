import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Bell, Check, CheckCheck } from 'lucide-react';
import { notificationsApi } from '@/features/notifications/notificationsApi';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';

export function NotificationBellPopover() {
  const queryClient = useQueryClient();
  const [open, setOpen] = useState(false);

  const unreadQuery = useQuery({
    queryKey: ['notifications', 'unread-count'],
    queryFn: notificationsApi.getUnreadCount,
    retry: false,
  });

  const feedQuery = useQuery({
    queryKey: ['notifications', 'popover'],
    queryFn: () => notificationsApi.list({ unreadOnly: false, page: 0, size: 5 }),
    enabled: open,
    retry: false,
  });

  const markReadMutation = useMutation({
    mutationFn: (id: string) => notificationsApi.markRead(id),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['notifications'] });
    },
  });

  const markAllMutation = useMutation({
    mutationFn: notificationsApi.markAllRead,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['notifications'] });
    },
  });

  const unreadCount = unreadQuery.data?.unreadCount ?? 0;

  return (
    <div className="relative">
      <Button
        type="button"
        variant="ghost"
        size="icon"
        aria-label="Notifications"
        onClick={() => setOpen((v) => !v)}
        className="relative"
      >
        <Bell className="h-4 w-4" />
        {unreadCount > 0 && (
          <span
            aria-label={`${unreadCount} unread notifications`}
            className="absolute -right-0.5 -top-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-primary px-1 text-[10px] font-bold text-primary-foreground"
          >
            {unreadCount > 99 ? '99+' : unreadCount}
          </span>
        )}
      </Button>

      {open && (
        <div className="absolute right-0 z-50 mt-2 w-80 rounded-2xl border border-white/15 bg-[#0F1422]/95 p-3 text-[#F8FAFC] shadow-2xl shadow-black/50 backdrop-blur-2xl">
          <div className="flex items-center justify-between border-b pb-2">
            <span className="text-xs font-semibold">Notifications</span>
            {unreadCount > 0 && (
              <Button
                type="button"
                size="sm"
                variant="ghost"
                className="h-6 px-2 text-[11px]"
                onClick={() => markAllMutation.mutate()}
              >
                <CheckCheck className="h-3 w-3" />
                Mark all read
              </Button>
            )}
          </div>

          <div className="my-2 max-h-64 space-y-2 overflow-y-auto">
            {feedQuery.isLoading ? (
              <p className="py-4 text-center text-xs text-muted-foreground">Loading...</p>
            ) : (feedQuery.data?.page.content ?? []).length === 0 ? (
              <p className="py-4 text-center text-xs text-muted-foreground">You are all caught up.</p>
            ) : (
              feedQuery.data!.page.content.map((n) => (
                <div
                  key={n.id}
                  className={`rounded border p-2 text-xs ${n.read ? 'opacity-70' : 'border-primary/30 bg-primary/5'}`}
                >
                  <div className="flex items-start justify-between gap-2">
                    <span className="font-semibold text-foreground">{n.title}</span>
                    {!n.read && (
                      <Button
                        type="button"
                        size="icon"
                        variant="ghost"
                        className="h-5 w-5 shrink-0"
                        aria-label={`Mark notification ${n.title} read`}
                        onClick={() => markReadMutation.mutate(n.id)}
                      >
                        <Check className="h-3 w-3" />
                      </Button>
                    )}
                  </div>
                  <p className="mt-0.5 text-[11px] text-muted-foreground">{n.message}</p>
                </div>
              ))
            )}
          </div>

          <div className="border-t pt-2 text-center">
            <Link
              to="/app/notifications"
              onClick={() => setOpen(false)}
              className="text-xs font-medium text-primary hover:underline"
            >
              Open Notification Center &amp; Preferences
              {unreadCount > 0 && (
                <Badge variant="secondary" className="ml-1.5 text-[10px]">
                  {unreadCount}
                </Badge>
              )}
            </Link>
          </div>
        </div>
      )}
    </div>
  );
}
