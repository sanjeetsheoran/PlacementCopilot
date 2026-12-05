import { useState } from 'react';
import { useQueries, useQuery } from '@tanstack/react-query';
import { Bot, Compass, HelpCircle, Mic, Sparkles } from 'lucide-react';
import { domainsApi } from '@/features/domains/domainsApi';
import { aiApi } from '@/features/ai/aiApi';
import { StudyAssistantView } from '@/features/ai/StudyAssistantView';
import { MockInterviewView } from '@/features/ai/MockInterviewView';
import { PracticeGeneratorView } from '@/features/ai/PracticeGeneratorView';
import { AiMentorView } from '@/features/ai/AiMentorView';
import type { TopicOption } from '@/features/productivity/DailyGoalsPanel';
import { Badge } from '@/components/ui/badge';
import { cn } from '@/lib/utils';

type AiTab = 'assistant' | 'interview' | 'practice' | 'mentor';

export function AiHubPage() {
  const [activeTab, setActiveTab] = useState<AiTab>('assistant');

  const myDomainsQuery = useQuery({
    queryKey: ['domains', 'me'],
    queryFn: domainsApi.getMyDomains,
  });

  const quotaQuery = useQuery({
    queryKey: ['ai', 'quota'],
    queryFn: aiApi.getQuota,
    retry: false,
  });

  const enrolledDomains = myDomainsQuery.data ?? [];
  const syllabiQueries = useQueries({
    queries: enrolledDomains.map((d) => ({
      queryKey: ['domains', 'syllabus', d.domainId],
      queryFn: () => domainsApi.getPublishedSyllabus(d.domainId),
      staleTime: 60_000,
    })),
  });

  const domainOptions = enrolledDomains.map((d) => ({
    id: d.domainId,
    name: d.name,
  }));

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

  const tabs: { id: AiTab; label: string; icon: typeof Bot }[] = [
    { id: 'assistant', label: 'Study Assistant', icon: Bot },
    { id: 'interview', label: 'Mock Interview', icon: Mic },
    { id: 'practice', label: 'Practice Generator', icon: HelpCircle },
    { id: 'mentor', label: 'AI Mentor', icon: Compass },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
            <Sparkles className="h-6 w-6 text-primary" />
            AI Career Coach &amp; Practice Hub
          </h1>
          <p className="text-sm text-muted-foreground">
            Server-side Gemini Study Assistant, Adaptive Mock Interviews, Rubric Evaluator, Question Drills, and AI Mentor.
          </p>
        </div>

        {quotaQuery.data && quotaQuery.data.length > 0 && (
          <div className="flex flex-wrap gap-1.5">
            {quotaQuery.data.map((q) => (
              <Badge key={q.featureKey} variant={q.enabled ? 'outline' : 'secondary'} className="text-[11px] font-mono">
                {q.featureKey.replace('_', ' ')}: {q.remainingToday}/{q.dailyLimit}
              </Badge>
            ))}
          </div>
        )}
      </div>

      <div className="flex flex-wrap gap-2 border-b pb-3" role="tablist" aria-label="AI Hub Features">
        {tabs.map((tab) => {
          const Icon = tab.icon;
          const isActive = activeTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              role="tab"
              aria-selected={isActive}
              onClick={() => setActiveTab(tab.id)}
              className={cn(
                'inline-flex items-center gap-2 rounded-md px-3 py-1.5 text-sm font-medium transition-colors',
                isActive
                  ? 'bg-primary text-primary-foreground'
                  : 'bg-muted/50 text-muted-foreground hover:bg-muted hover:text-foreground'
              )}
            >
              <Icon className="h-4 w-4" />
              {tab.label}
            </button>
          );
        })}
      </div>

      {activeTab === 'assistant' && (
        <StudyAssistantView domainOptions={domainOptions} topicOptions={topicOptions} />
      )}
      {activeTab === 'interview' && (
        <MockInterviewView domainOptions={domainOptions} topicOptions={topicOptions} />
      )}
      {activeTab === 'practice' && <PracticeGeneratorView topicOptions={topicOptions} />}
      {activeTab === 'mentor' && <AiMentorView />}
    </div>
  );
}
