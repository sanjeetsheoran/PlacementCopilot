import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { BookOpen, Bot, MessageSquarePlus, Send, Sparkles, User as UserIcon } from 'lucide-react';
import { aiApi } from '@/features/ai/aiApi';
import { studyMessageSchema, type StudyMessageFormValues } from '@/features/ai/aiSchemas';
import type { TopicOption } from '@/features/productivity/DailyGoalsPanel';
import { ApiClientError } from '@/lib/apiClient';
import { ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Select } from '@/components/ui/form-controls';
import { cn } from '@/lib/utils';

interface StudyStructuredPayload {
  answer?: string;
  keyConcepts?: string[];
  followUpSuggestions?: string[];
  practicePrompt?: string;
}

function parseStructured(raw: string | null): StudyStructuredPayload | null {
  if (!raw) return null;
  try {
    return JSON.parse(raw) as StudyStructuredPayload;
  } catch {
    return null;
  }
}

export function StudyAssistantView({
  domainOptions,
  topicOptions,
}: {
  domainOptions: { id: string; name: string }[];
  topicOptions: TopicOption[];
}) {
  const queryClient = useQueryClient();
  const [activeSessionId, setActiveSessionId] = useState<string | null>(null);
  const [selectedDomainId, setSelectedDomainId] = useState('');
  const [selectedTopicId, setSelectedTopicId] = useState('');
  const [includeRagContext, setIncludeRagContext] = useState(true);
  const [expandedCitationKey, setExpandedCitationKey] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const sessionsQuery = useQuery({
    queryKey: ['ai', 'sessions', 'STUDY_ASSISTANT'],
    queryFn: () => aiApi.listSessions({ type: 'STUDY_ASSISTANT', page: 0, size: 15 }),
  });

  useEffect(() => {
    if (!activeSessionId && sessionsQuery.data && sessionsQuery.data.content.length > 0) {
      setActiveSessionId(sessionsQuery.data.content[0].id);
    }
  }, [activeSessionId, sessionsQuery.data]);

  const detailQuery = useQuery({
    queryKey: ['ai', 'session', activeSessionId],
    queryFn: () => aiApi.getSessionDetail(activeSessionId!),
    enabled: Boolean(activeSessionId),
  });

  const {
    register,
    handleSubmit,
    setValue,
    reset,
    formState: { errors },
  } = useForm<StudyMessageFormValues>({
    resolver: zodResolver(studyMessageSchema),
    defaultValues: { message: '' },
  });

  const createSessionMutation = useMutation({
    mutationFn: () => {
      const topic = topicOptions.find((t) => t.topicId === selectedTopicId);
      return aiApi.createStudySession({
        domainId: selectedDomainId || topic?.domainId || undefined,
        topicId: selectedTopicId || undefined,
      });
    },
    onSuccess: async (session) => {
      setErrorMsg(null);
      setActiveSessionId(session.id);
      await queryClient.invalidateQueries({ queryKey: ['ai', 'sessions'] });
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to start Study Assistant session');
    },
  });

  const sendMessageMutation = useMutation({
    mutationFn: async (values: StudyMessageFormValues) => {
      let sessionId = activeSessionId;
      if (!sessionId) {
        const topic = topicOptions.find((t) => t.topicId === selectedTopicId);
        const created = await aiApi.createStudySession({
          domainId: selectedDomainId || topic?.domainId || undefined,
          topicId: selectedTopicId || undefined,
        });
        sessionId = created.id;
        setActiveSessionId(sessionId);
      }
      return aiApi.sendStudyMessage(sessionId, {
        message: values.message,
        includeRagContext,
      });
    },
    onSuccess: async (reply) => {
      setErrorMsg(null);
      reset({ message: '' });
      setActiveSessionId(reply.sessionId);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['ai', 'session', reply.sessionId] }),
        queryClient.invalidateQueries({ queryKey: ['ai', 'sessions'] }),
        queryClient.invalidateQueries({ queryKey: ['ai', 'quota'] }),
      ]);
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Study Assistant failed to respond');
    },
  });

  const sessions = sessionsQuery.data?.content ?? [];
  const messages = detailQuery.data?.messages ?? [];

  return (
    <div className="grid gap-4 lg:grid-cols-[280px_1fr]">
      {/* Session Sidebar */}
      <Card className="h-fit">
        <CardHeader className="pb-3">
          <CardTitle className="text-base">Study Sessions</CardTitle>
          <CardDescription className="text-xs">Context-aware Gemini tutoring</CardDescription>
        </CardHeader>
        <CardContent className="space-y-3">
          <div className="space-y-2 rounded-md border bg-muted/30 p-2.5">
            <Select
              aria-label="Filter study domain"
              value={selectedDomainId}
              onChange={(e) => setSelectedDomainId(e.target.value)}
            >
              <option value="">All Enrolled Domains</option>
              {domainOptions.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.name}
                </option>
              ))}
            </Select>
            <Select
              aria-label="Select study topic"
              value={selectedTopicId}
              onChange={(e) => setSelectedTopicId(e.target.value)}
            >
              <option value="">General Topic</option>
              {topicOptions.map((t) => (
                <option key={t.topicId} value={t.topicId}>
                  {t.title} ({t.domainName})
                </option>
              ))}
            </Select>
            <Button
              type="button"
              size="sm"
              className="w-full"
              onClick={() => createSessionMutation.mutate()}
              disabled={createSessionMutation.isPending}
            >
              <MessageSquarePlus className="h-4 w-4" />
              New Study Chat
            </Button>
          </div>

          {sessionsQuery.isLoading && <LoadingState message="Loading sessions..." />}
          {sessions.length === 0 && !sessionsQuery.isLoading ? (
            <p className="text-xs text-muted-foreground">No previous chats yet. Ask a question to start.</p>
          ) : (
            <div className="space-y-1">
              {sessions.map((s) => (
                <button
                  key={s.id}
                  type="button"
                  onClick={() => {
                    setErrorMsg(null);
                    setActiveSessionId(s.id);
                  }}
                  className={cn(
                    'w-full rounded-md border px-2.5 py-2 text-left text-xs transition-colors',
                    activeSessionId === s.id
                      ? 'border-primary bg-primary/10 font-medium text-primary'
                      : 'border-transparent hover:bg-muted'
                  )}
                >
                  <p className="truncate">{s.title}</p>
                  <p className="truncate text-[11px] text-muted-foreground">
                    {s.topicTitle || s.domainName || 'General Prep'}
                  </p>
                </button>
              ))}
            </div>
          )}
        </CardContent>
      </Card>

      {/* Main Conversation Workspace */}
      <Card className="flex flex-col">
        <CardHeader className="border-b pb-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <CardTitle className="flex items-center gap-2 text-base">
                <Bot className="h-4 w-4 text-primary" />
                {detailQuery.data?.session.title || 'AI Study Assistant'}
              </CardTitle>
              <CardDescription className="text-xs">
                Structured concept breakdown, follow-ups, and micro-practice exercises
              </CardDescription>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              {detailQuery.data?.session.topicTitle && (
                <Badge variant="secondary">{detailQuery.data.session.topicTitle}</Badge>
              )}
              <label className="flex items-center gap-1.5 text-xs text-muted-foreground cursor-pointer">
                <input
                  type="checkbox"
                  checked={includeRagContext}
                  onChange={(e) => setIncludeRagContext(e.target.checked)}
                />
                <span>Use Knowledge Base (RAG)</span>
              </label>
            </div>
          </div>
        </CardHeader>

        <CardContent className="flex flex-1 flex-col justify-between space-y-4 pt-4">
          {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

          {detailQuery.isError ? (
            <ErrorState
              error={detailQuery.error}
              fallbackMessage="Could not load conversation history."
              onRetry={() => detailQuery.refetch()}
            />
          ) : messages.length === 0 ? (
            <div className="flex min-h-[240px] flex-col items-center justify-center rounded-md border border-dashed p-6 text-center">
              <Sparkles className="mb-2 h-6 w-6 text-primary" />
              <p className="text-sm font-medium">Ask anything about your enrolled topics</p>
              <p className="mt-1 max-w-md text-xs text-muted-foreground">
                Ask for intuition, time/space trade-offs, design comparisons, or interview edge cases.
              </p>
            </div>
          ) : (
            <div className="max-h-[460px] space-y-3 overflow-y-auto pr-1">
              {messages.map((m) => {
                const isUser = m.role === 'USER';
                const parsed = !isUser ? parseStructured(m.structuredPayloadJson) : null;
                return (
                  <div
                    key={m.id}
                    className={cn(
                      'rounded-lg border p-3 text-sm',
                      isUser ? 'ml-8 bg-primary/5 border-primary/20' : 'mr-4 bg-card'
                    )}
                  >
                    <div className="mb-1.5 flex items-center gap-1.5 text-xs font-semibold text-muted-foreground">
                      {isUser ? (
                        <>
                          <UserIcon className="h-3.5 w-3.5" /> You
                        </>
                      ) : (
                        <>
                          <Bot className="h-3.5 w-3.5 text-primary" /> PlacementCopilot AI
                        </>
                      )}
                    </div>
                    <p className="whitespace-pre-wrap text-sm leading-relaxed">{m.content}</p>

                    {parsed?.keyConcepts && parsed.keyConcepts.length > 0 && (
                      <div className="mt-3 flex flex-wrap gap-1.5">
                        {parsed.keyConcepts.map((c, idx) => (
                          <Badge key={idx} variant="secondary" className="text-[11px]">
                            {c}
                          </Badge>
                        ))}
                      </div>
                    )}

                    {parsed?.practicePrompt && (
                      <div className="mt-2.5 rounded border bg-muted/40 p-2 text-xs">
                        <span className="font-semibold">Quick Practice: </span>
                        {parsed.practicePrompt}
                      </div>
                    )}

                    {m.verifiedCitations && m.verifiedCitations.length > 0 && (
                      <div className="mt-2.5 space-y-1.5 border-t pt-2">
                        <p className="flex items-center gap-1 text-[11px] font-semibold text-muted-foreground">
                          <BookOpen className="h-3 w-3 text-primary" />
                          Verified Knowledge Sources
                        </p>
                        <div className="flex flex-wrap gap-1.5">
                          {m.verifiedCitations.map((cit) => {
                            const key = `${m.id}-${cit.sourceId}`;
                            const isOpen = expandedCitationKey === key;
                            return (
                              <button
                                key={cit.sourceId}
                                type="button"
                                title={cit.snippet}
                                onClick={() => setExpandedCitationKey(isOpen ? null : key)}
                                className="inline-flex items-center gap-1 rounded-md border border-primary/30 bg-primary/5 px-2 py-0.5 text-[11px] font-medium text-primary hover:bg-primary/10"
                              >
                                [{cit.sourceId}] {cit.documentTitle} &middot; #{cit.chunkIndex} ({Math.round(cit.similarity * 100)}%)
                              </button>
                            );
                          })}
                        </div>
                        {m.verifiedCitations.map((cit) => {
                          const key = `${m.id}-${cit.sourceId}`;
                          if (expandedCitationKey !== key) return null;
                          return (
                            <div key={key} className="rounded border bg-muted/50 p-2 text-[11px] text-muted-foreground">
                              <span className="font-semibold text-foreground">{cit.documentTitle}: </span>
                              {cit.snippet}
                            </div>
                          );
                        })}
                      </div>
                    )}

                    {parsed?.followUpSuggestions && parsed.followUpSuggestions.length > 0 && (
                      <div className="mt-2.5 flex flex-wrap gap-1.5">
                        {parsed.followUpSuggestions.map((f, idx) => (
                          <button
                            key={idx}
                            type="button"
                            onClick={() => setValue('message', f)}
                            className="rounded-full border px-2.5 py-0.5 text-[11px] text-primary hover:bg-primary/10"
                          >
                            {f}
                          </button>
                        ))}
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          )}

          <form
            onSubmit={handleSubmit((vals) => sendMessageMutation.mutate(vals))}
            className="space-y-1.5 border-t pt-3"
          >
            <div className="flex gap-2">
              <Input
                placeholder="Ask a conceptual question or request an example..."
                aria-label="Study Assistant question"
                {...register('message')}
              />
              <Button type="submit" disabled={sendMessageMutation.isPending}>
                <Send className="h-4 w-4" />
                {sendMessageMutation.isPending ? 'Thinking...' : 'Ask'}
              </Button>
            </div>
            {errors.message && <p className="text-xs text-destructive">{errors.message.message}</p>}
          </form>
        </CardContent>
      </Card>
    </div>
  );
}
