import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  BookOpen,
  Check,
  Code2,
  ExternalLink,
  FileText,
  Lightbulb,
  Loader2,
  NotebookPen,
  Save,
  Sparkles,
  Video,
} from 'lucide-react';
import { aiApi } from '@/features/ai/aiApi';
import { ApiClientError } from '@/lib/apiClient';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Textarea } from '@/components/ui/form-controls';
import { cn } from '@/lib/utils';
import type { LearningResourceDto, RagCitationDto, TopicStudyBlueprintDto } from '@/types/api';

interface ResourceGroup {
  key: 'videos' | 'docs' | 'practice';
  label: string;
  items: LearningResourceDto[];
}

function groupResources(resources: LearningResourceDto[]): ResourceGroup[] {
  const videos = resources.filter((r) => r.resourceType === 'VIDEO');
  const docs = resources.filter(
    (r) =>
      r.resourceType === 'DOCUMENTATION' ||
      r.resourceType === 'ARTICLE' ||
      r.resourceType === 'NOTES'
  );
  const practice = resources.filter((r) => r.resourceType === 'PRACTICE');

  const groups: ResourceGroup[] = [
    { key: 'videos', label: 'Videos', items: videos },
    { key: 'docs', label: 'Docs & Notes', items: docs },
    { key: 'practice', label: 'Practice & Labs', items: practice },
  ];
  return groups.filter((g) => g.items.length > 0);
}

function GroupIcon({ groupKey }: { groupKey: ResourceGroup['key'] }) {
  if (groupKey === 'videos') {
    return <Video className="h-3.5 w-3.5 text-rose-500" />;
  }
  if (groupKey === 'practice') {
    return <Code2 className="h-3.5 w-3.5 text-emerald-500" />;
  }
  return <FileText className="h-3.5 w-3.5 text-sky-500" />;
}

export function TopicResourcesAndBlueprint({
  topicId,
  domainId,
  resources,
  compact = false,
}: {
  topicId: string;
  domainId?: string;
  resources: LearningResourceDto[];
  compact?: boolean;
}) {
  const queryClient = useQueryClient();
  const [expandedCitationId, setExpandedCitationId] = useState<string | null>(null);
  const [notesDraft, setNotesDraft] = useState('');
  const [notesSavedNotice, setNotesSavedNotice] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const savedBlueprintQuery = useQuery({
    queryKey: ['ai', 'topic-blueprint', topicId],
    queryFn: () => aiApi.getTopicBlueprint(topicId),
    enabled: Boolean(topicId),
    retry: false,
  });

  const activeRecord: TopicStudyBlueprintDto | null = savedBlueprintQuery.data ?? null;
  const hasBlueprint = Boolean(activeRecord?.overviewAndWhyItMatters);

  useEffect(() => {
    if (activeRecord) {
      setNotesDraft(activeRecord.userNotes ?? '');
      if (activeRecord.verifiedCitations.length > 0) {
        setExpandedCitationId((prev) => prev ?? activeRecord.verifiedCitations[0].sourceId);
      }
    }
  }, [activeRecord?.topicId, activeRecord?.generatedAt, activeRecord?.userNotes]);

  const generateMutation = useMutation({
    mutationFn: () => aiApi.generateTopicBlueprint(topicId, domainId),
    onSuccess: (data) => {
      setErrorMsg(null);
      queryClient.setQueryData(['ai', 'topic-blueprint', topicId], data);
      setExpandedCitationId(data.verifiedCitations[0]?.sourceId ?? null);
    },
    onError: (err) => {
      setErrorMsg(
        err instanceof ApiClientError
          ? err.message
          : 'Could not generate AI Study Blueprint right now.'
      );
    },
  });

  const saveNotesMutation = useMutation({
    mutationFn: () => aiApi.saveTopicBlueprintNotes(topicId, notesDraft),
    onSuccess: (data) => {
      setErrorMsg(null);
      queryClient.setQueryData(['ai', 'topic-blueprint', topicId], data);
      setNotesSavedNotice(true);
      setTimeout(() => setNotesSavedNotice(false), 2500);
    },
    onError: (err) => {
      setErrorMsg(
        err instanceof ApiClientError ? err.message : 'Could not save revision notes.'
      );
    },
  });

  const groups = groupResources(resources);

  return (
    <div className="space-y-4">
      {/* Grouped Curated Learning Resources */}
      <div className="space-y-2.5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <span className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
            Curated Learning Resources
          </span>
          <span className="text-xs text-muted-foreground">
            {resources.length} {resources.length === 1 ? 'resource' : 'resources'}
          </span>
        </div>

        {groups.length === 0 ? (
          <p className="text-sm text-muted-foreground">
            No curated links attached to this topic yet.
          </p>
        ) : (
          <div className={cn('grid gap-3', compact ? 'md:grid-cols-3' : 'grid-cols-1')}>
            {groups.map((group) => (
              <div
                key={group.key}
                className="space-y-2 rounded-md border bg-muted/20 p-3"
                data-testid={`resource-group-${group.key}`}
              >
                <div className="flex items-center gap-1.5 text-xs font-semibold text-foreground">
                  <GroupIcon groupKey={group.key} />
                  <span>{group.label}</span>
                  <span className="ml-auto text-[11px] font-normal text-muted-foreground">
                    {group.items.length}
                  </span>
                </div>
                <div className="space-y-1.5">
                  {group.items.map((res) => (
                    <a
                      key={res.id}
                      href={res.url}
                      target="_blank"
                      rel="noreferrer"
                      className="flex items-center justify-between gap-2 rounded border bg-background px-2.5 py-2 text-xs transition-colors hover:border-primary hover:text-primary"
                    >
                      <div className="min-w-0">
                        <p className="truncate font-medium">{res.title}</p>
                        <p className="text-[11px] text-muted-foreground">
                          {res.resourceType} · {res.difficulty}
                        </p>
                      </div>
                      <ExternalLink className="h-3.5 w-3.5 shrink-0" />
                    </a>
                  ))}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* AI + RAG Study Blueprint */}
      <div className="space-y-3 rounded-lg border bg-primary/[0.02] p-3.5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="space-y-0.5">
            <div className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wider text-primary">
              <Sparkles className="h-3.5 w-3.5" />
              <span>AI + RAG Topic Study Blueprint</span>
              {hasBlueprint && (
                <Badge variant="secondary" className="text-[10px]">
                  Saved
                </Badge>
              )}
            </div>
            <p className="text-xs text-muted-foreground">
              Synthesizes your subtopic order with indexed placement notes into a saved study plan.
            </p>
          </div>
          <Button
            type="button"
            size="sm"
            variant={hasBlueprint ? 'outline' : 'default'}
            disabled={generateMutation.isPending}
            onClick={() => generateMutation.mutate()}
            className="gap-1.5"
          >
            {generateMutation.isPending ? (
              <>
                <Loader2 className="h-3.5 w-3.5 animate-spin" />
                Generating Blueprint...
              </>
            ) : (
              <>
                <Sparkles className="h-3.5 w-3.5" />
                {hasBlueprint ? 'Regenerate Blueprint' : 'Generate AI + RAG Study Blueprint'}
              </>
            )}
          </Button>
        </div>

        {savedBlueprintQuery.isLoading && (
          <p className="text-xs text-muted-foreground">Checking saved study blueprint...</p>
        )}

        {errorMsg && (
          <Alert variant="destructive" className="py-2 text-xs">
            {errorMsg}
          </Alert>
        )}

        {hasBlueprint && activeRecord && (
          <div className="space-y-4 border-t pt-3 text-sm" data-testid="topic-study-blueprint">
            <div className="space-y-1.5">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h4 className="font-semibold">Overview & Interview Relevance</h4>
                <div className="flex items-center gap-1.5">
                  {activeRecord.modelUsed && (
                    <Badge variant="outline" className="font-mono text-[11px]">
                      {activeRecord.modelUsed}
                    </Badge>
                  )}
                  {activeRecord.generatedAt && (
                    <span className="text-[11px] text-muted-foreground">
                      Saved {new Date(activeRecord.generatedAt).toLocaleDateString()}
                    </span>
                  )}
                </div>
              </div>
              <p className="text-xs leading-relaxed text-muted-foreground">
                {activeRecord.overviewAndWhyItMatters}
              </p>
            </div>

            {activeRecord.stepByStepPlan.length > 0 && (
              <div className="space-y-2">
                <h4 className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                  Step-by-Step Study Sequence
                </h4>
                <div className="space-y-2">
                  {activeRecord.stepByStepPlan.map((step, idx) => (
                    <div key={`${step.phaseLabel}-${idx}`} className="rounded-md border bg-background p-3">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <span className="text-xs font-semibold">{step.phaseLabel}</span>
                        <Badge variant="secondary" className="text-[11px]">
                          {step.estimatedDuration}
                        </Badge>
                      </div>
                      {step.focusSubtopics.length > 0 && (
                        <div className="mt-1.5 flex flex-wrap gap-1">
                          {step.focusSubtopics.map((sub) => (
                            <Badge key={sub} variant="outline" className="text-[11px] font-normal">
                              {sub}
                            </Badge>
                          ))}
                        </div>
                      )}
                      {step.actionableTasks.length > 0 && (
                        <ul className="mt-2 list-disc space-y-1 pl-4 text-xs text-muted-foreground">
                          {step.actionableTasks.map((task) => (
                            <li key={task}>{task}</li>
                          ))}
                        </ul>
                      )}
                    </div>
                  ))}
                </div>
              </div>
            )}

            {activeRecord.mustKnowConcepts.length > 0 && (
              <div className="space-y-1.5">
                <h4 className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                  <BookOpen className="h-3.5 w-3.5" />
                  Must-Know Concepts & Pitfalls
                </h4>
                <ul className="grid gap-1.5 sm:grid-cols-2">
                  {activeRecord.mustKnowConcepts.map((concept) => (
                    <li
                      key={concept}
                      className="rounded border bg-background px-2.5 py-1.5 text-xs text-foreground"
                    >
                      {concept}
                    </li>
                  ))}
                </ul>
              </div>
            )}

            {activeRecord.practiceAndMiniProject && (
              <div className="rounded-md border border-emerald-500/30 bg-emerald-500/[0.04] p-3">
                <p className="text-xs font-semibold text-emerald-700 dark:text-emerald-400">
                  Hands-On Practice & Mini-Project
                </p>
                <p className="mt-1 text-xs leading-relaxed text-muted-foreground">
                  {activeRecord.practiceAndMiniProject}
                </p>
              </div>
            )}

            {activeRecord.topInterviewQuestions.length > 0 && (
              <div className="space-y-2">
                <h4 className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                  <Lightbulb className="h-3.5 w-3.5" />
                  High-Yield Interview Questions
                </h4>
                <div className="space-y-2">
                  {activeRecord.topInterviewQuestions.map((qa, idx) => (
                    <div key={`${qa.question}-${idx}`} className="rounded-md border bg-background p-2.5 text-xs">
                      <p className="font-medium text-foreground">{qa.question}</p>
                      <p className="mt-1 text-muted-foreground">
                        <span className="font-semibold text-foreground">Answer hint:</span>{' '}
                        {qa.answerHint}
                      </p>
                    </div>
                  ))}
                </div>
              </div>
            )}

            {activeRecord.verifiedCitations.length > 0 && (
              <RagCitationsStrip
                citations={activeRecord.verifiedCitations}
                expandedSourceId={expandedCitationId}
                onToggle={(id) =>
                  setExpandedCitationId((prev) => (prev === id ? null : id))
                }
              />
            )}
          </div>
        )}

        {/* Personal Revision Notes (persisted per user + topic) */}
        <div className="space-y-2 border-t pt-3" data-testid="blueprint-revision-notes">
          <div className="flex items-center justify-between gap-2">
            <label
              htmlFor={`blueprint-notes-${topicId}`}
              className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wider text-muted-foreground"
            >
              <NotebookPen className="h-3.5 w-3.5" />
              My Revision Notes
            </label>
            {notesSavedNotice && (
              <span className="inline-flex items-center gap-1 text-xs font-medium text-emerald-600 dark:text-emerald-400">
                <Check className="h-3.5 w-3.5" />
                Saved
              </span>
            )}
          </div>
          <Textarea
            id={`blueprint-notes-${topicId}`}
            rows={3}
            value={notesDraft}
            onChange={(e) => setNotesDraft(e.target.value)}
            placeholder="Jot key formulas, tricky edge cases, or personal revision takeaways..."
            className="text-xs"
          />
          <div className="flex justify-end">
            <Button
              type="button"
              size="sm"
              variant="secondary"
              disabled={saveNotesMutation.isPending}
              onClick={() => saveNotesMutation.mutate()}
              className="gap-1.5"
            >
              <Save className="h-3.5 w-3.5" />
              {saveNotesMutation.isPending ? 'Saving Notes...' : 'Save Notes'}
            </Button>
          </div>
        </div>
      </div>
    </div>
  );
}

function RagCitationsStrip({
  citations,
  expandedSourceId,
  onToggle,
}: {
  citations: RagCitationDto[];
  expandedSourceId: string | null;
  onToggle: (sourceId: string) => void;
}) {
  const activeCitation = citations.find((c) => c.sourceId === expandedSourceId) ?? null;

  return (
    <div className="space-y-2 border-t pt-2.5" data-testid="blueprint-rag-citations">
      <p className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
        Verified RAG Knowledge Citations
      </p>
      <div className="flex flex-wrap gap-1.5">
        {citations.map((cit) => {
          const isOpen = expandedSourceId === cit.sourceId;
          return (
            <button
              key={cit.sourceId}
              type="button"
              onClick={() => onToggle(cit.sourceId)}
              className={cn(
                'inline-flex items-center gap-1.5 rounded-full border px-2.5 py-1 text-xs transition-colors',
                isOpen
                  ? 'border-primary bg-primary/10 text-primary'
                  : 'bg-background text-muted-foreground hover:border-primary/60 hover:text-foreground'
              )}
            >
              <span className="font-mono font-semibold">[{cit.sourceId}]</span>
              <span>{cit.documentTitle}</span>
              <span className="opacity-75">· {Math.round(cit.similarity * 100)}%</span>
            </button>
          );
        })}
      </div>
      {activeCitation && (
        <div className="rounded-md border bg-muted/40 p-2.5 text-xs">
          <p className="font-medium text-foreground">
            {activeCitation.documentTitle} (Chunk #{activeCitation.chunkIndex})
          </p>
          <p className="mt-1 whitespace-pre-wrap text-muted-foreground">
            {activeCitation.snippet}
          </p>
        </div>
      )}
    </div>
  );
}
