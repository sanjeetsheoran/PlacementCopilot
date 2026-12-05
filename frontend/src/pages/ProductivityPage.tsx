import { useQueries, useQuery } from '@tanstack/react-query';
import { Flame } from 'lucide-react';
import { domainsApi } from '@/features/domains/domainsApi';
import { DailyGoalsPanel, type TopicOption } from '@/features/productivity/DailyGoalsPanel';
import { StudyTimerCard } from '@/features/productivity/StudyTimerCard';
import { StreakHeatmapWidget } from '@/features/productivity/StreakHeatmapWidget';

export function ProductivityPage() {
  const myDomainsQuery = useQuery({
    queryKey: ['domains', 'me'],
    queryFn: domainsApi.getMyDomains,
  });

  const enrolledDomains = myDomainsQuery.data ?? [];
  const syllabiQueries = useQueries({
    queries: enrolledDomains.map((d) => ({
      queryKey: ['domains', 'syllabus', d.domainId],
      queryFn: () => domainsApi.getPublishedSyllabus(d.domainId),
      staleTime: 60_000,
    })),
  });

  const topicMap = new Map<string, TopicOption>();
  for (const q of syllabiQueries) {
    if (!q.data) continue;
    for (const topic of q.data.topics) {
      if (!topicMap.has(topic.id)) {
        topicMap.set(topic.id, {
          topicId: topic.id,
          title: topic.title,
          domainId: q.data.domain.id,
          domainName: q.data.domain.name,
        });
      }
    }
  }
  const topicOptions = Array.from(topicMap.values());

  return (
    <div className="space-y-6">
      <div>
        <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
          <Flame className="h-6 w-6 text-primary" />
          Daily Productivity &amp; Streaks
        </h1>
        <p className="text-sm text-muted-foreground">
          Manage your 3 daily core priorities, run a live study timer, and track 90-day consistency.
        </p>
      </div>

      <StreakHeatmapWidget />

      <div className="grid gap-6 lg:grid-cols-2">
        <DailyGoalsPanel topicOptions={topicOptions} />
        <StudyTimerCard topicOptions={topicOptions} />
      </div>
    </div>
  );
}
