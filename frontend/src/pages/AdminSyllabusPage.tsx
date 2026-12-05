import { useEffect, useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { BookOpen, Edit2, Plus, Trash2 } from 'lucide-react';
import { adminSyllabusApi } from '@/features/admin/adminSyllabusApi';
import { ApiClientError } from '@/lib/apiClient';
import { ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Select, Textarea } from '@/components/ui/form-controls';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import type { AdminSubtopicDto, AdminTopicDto } from '@/types/api';

export function AdminSyllabusPage() {
  const queryClient = useQueryClient();

  const [selectedTopicId, setSelectedTopicId] = useState<string>('');
  const [editingTopic, setEditingTopic] = useState<AdminTopicDto | null>(null);

  // Topic form
  const [slug, setSlug] = useState('');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [weight, setWeight] = useState('10');
  const [estimatedHours, setEstimatedHours] = useState('8');
  const [difficulty, setDifficulty] = useState<'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED'>('INTERMEDIATE');
  const [active, setActive] = useState(true);

  // Subtopic form
  const [editingSubtopic, setEditingSubtopic] = useState<AdminSubtopicDto | null>(null);
  const [subTitle, setSubTitle] = useState('');
  const [subDesc, setSubDesc] = useState('');
  const [subOrder, setSubOrder] = useState('1');
  const [subMinutes, setSubMinutes] = useState('45');

  // Learning Resource form
  const [resTitle, setResTitle] = useState('');
  const [resUrl, setResUrl] = useState('');
  const [resType, setResType] = useState<'ARTICLE' | 'VIDEO' | 'DOCUMENTATION' | 'PRACTICE' | 'NOTES'>('ARTICLE');
  const [resDifficulty, setResDifficulty] = useState<'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED'>('INTERMEDIATE');
  const [resOrder, setResOrder] = useState('1');

  // Domain-topic mapping state
  const [mappingDomainId, setMappingDomainId] = useState('');
  const [mappingVersionId, setMappingVersionId] = useState('');
  const [mappingItems, setMappingItems] = useState<
    Array<{ topicId: string; topicTitle: string; displayOrder: number; core: boolean }>
  >([]);
  const [addTopicToMappingId, setAddTopicToMappingId] = useState('');

  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const topicsQuery = useQuery({
    queryKey: ['admin', 'topics'],
    queryFn: adminSyllabusApi.listTopics,
  });

  const domainsQuery = useQuery({
    queryKey: ['admin', 'domains'],
    queryFn: adminSyllabusApi.listDomains,
  });

  const versionsQuery = useQuery({
    queryKey: ['admin', 'versions'],
    queryFn: adminSyllabusApi.listSyllabusVersions,
  });

  useEffect(() => {
    if (topicsQuery.data && topicsQuery.data.length > 0 && !selectedTopicId) {
      setSelectedTopicId(topicsQuery.data[0].id);
    }
  }, [topicsQuery.data, selectedTopicId]);

  useEffect(() => {
    if (domainsQuery.data && domainsQuery.data.length > 0 && !mappingDomainId) {
      setMappingDomainId(domainsQuery.data[0].id);
    }
  }, [domainsQuery.data, mappingDomainId]);

  useEffect(() => {
    if (versionsQuery.data && versionsQuery.data.length > 0 && !mappingVersionId) {
      const preferred =
        versionsQuery.data.find((v) => v.status === 'DRAFT') ??
        versionsQuery.data.find((v) => v.status === 'PUBLISHED') ??
        versionsQuery.data[0];
      setMappingVersionId(preferred.id);
    }
  }, [versionsQuery.data, mappingVersionId]);

  const domainMappingsQuery = useQuery({
    queryKey: ['admin', 'domain-topics', mappingDomainId, mappingVersionId],
    queryFn: () => adminSyllabusApi.getDomainTopics(mappingDomainId, mappingVersionId),
    enabled: Boolean(mappingDomainId && mappingVersionId),
  });

  useEffect(() => {
    if (domainMappingsQuery.data) {
      setMappingItems(
        domainMappingsQuery.data.map((m) => ({
          topicId: m.topicId,
          topicTitle: m.topicTitle,
          displayOrder: m.displayOrder,
          core: m.core,
        }))
      );
    }
  }, [domainMappingsQuery.data]);

  const invalidateAll = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['admin'] }),
      queryClient.invalidateQueries({ queryKey: ['domains'] }),
      queryClient.invalidateQueries({ queryKey: ['roadmap'] }),
      queryClient.invalidateQueries({ queryKey: ['progress'] }),
    ]);
  };

  const resetTopicForm = () => {
    setEditingTopic(null);
    setSlug('');
    setTitle('');
    setDescription('');
    setWeight('10');
    setEstimatedHours('8');
    setDifficulty('INTERMEDIATE');
    setActive(true);
  };

  const startEditTopic = (t: AdminTopicDto) => {
    setEditingTopic(t);
    setSlug(t.slug);
    setTitle(t.title);
    setDescription(t.description ?? '');
    setWeight(String(t.weight));
    setEstimatedHours(String(t.estimatedHours));
    setDifficulty(t.difficulty);
    setActive(t.active);
    setSelectedTopicId(t.id);
  };

  const createTopicMutation = useMutation({
    mutationFn: adminSyllabusApi.createTopic,
    onSuccess: async (created) => {
      setErrorMsg(null);
      setFeedback(`Created canonical topic "${created.title}".`);
      setSelectedTopicId(created.id);
      resetTopicForm();
      await invalidateAll();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to create topic.');
    },
  });

  const updateTopicMutation = useMutation({
    mutationFn: ({ id, body }: { id: string; body: Parameters<typeof adminSyllabusApi.updateTopic>[1] }) =>
      adminSyllabusApi.updateTopic(id, body),
    onSuccess: async (updated) => {
      setErrorMsg(null);
      setFeedback(`Updated canonical topic "${updated.title}".`);
      resetTopicForm();
      await invalidateAll();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to update topic.');
    },
  });

  const createSubtopicMutation = useMutation({
    mutationFn: ({ topicId, body }: { topicId: string; body: Parameters<typeof adminSyllabusApi.createSubtopic>[1] }) =>
      adminSyllabusApi.createSubtopic(topicId, body),
    onSuccess: async (sub) => {
      setErrorMsg(null);
      setFeedback(`Added subtopic "${sub.title}".`);
      setSubTitle('');
      setSubDesc('');
      await invalidateAll();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to add subtopic.');
    },
  });

  const updateSubtopicMutation = useMutation({
    mutationFn: ({ id, body }: { id: string; body: Parameters<typeof adminSyllabusApi.updateSubtopic>[1] }) =>
      adminSyllabusApi.updateSubtopic(id, body),
    onSuccess: async (sub) => {
      setErrorMsg(null);
      setFeedback(`Updated subtopic "${sub.title}".`);
      setEditingSubtopic(null);
      setSubTitle('');
      setSubDesc('');
      await invalidateAll();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to update subtopic.');
    },
  });

  const deleteSubtopicMutation = useMutation({
    mutationFn: adminSyllabusApi.deleteSubtopic,
    onSuccess: async () => {
      setErrorMsg(null);
      setFeedback('Subtopic removed/deactivated.');
      await invalidateAll();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to remove subtopic.');
    },
  });

  const saveDomainMappingsMutation = useMutation({
    mutationFn: () =>
      adminSyllabusApi.replaceDomainTopics(mappingDomainId, {
        syllabusVersionId: mappingVersionId,
        items: mappingItems.map((m, idx) => ({
          topicId: m.topicId,
          displayOrder: Number(m.displayOrder) >= 0 ? Number(m.displayOrder) : idx + 1,
          core: m.core,
        })),
      }),
    onSuccess: async () => {
      setErrorMsg(null);
      setFeedback('Saved domain-topic mapping and display order.');
      await invalidateAll();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to update domain mapping.');
    },
  });

  const resourcesQuery = useQuery({
    queryKey: ['admin', 'resources', selectedTopicId],
    queryFn: () => adminSyllabusApi.listResources(selectedTopicId),
    enabled: Boolean(selectedTopicId),
    retry: false,
  });

  const createResourceMutation = useMutation({
    mutationFn: () =>
      adminSyllabusApi.createResource({
        topicId: selectedTopicId,
        title: resTitle,
        resourceType: resType,
        url: resUrl,
        difficulty: resDifficulty,
        displayOrder: Number(resOrder) || 1,
      }),
    onSuccess: async (created) => {
      setErrorMsg(null);
      setFeedback(`Added learning resource "${created.title}".`);
      setResTitle('');
      setResUrl('');
      await invalidateAll();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to add learning resource.');
    },
  });

  const deleteResourceMutation = useMutation({
    mutationFn: (resourceId: string) => adminSyllabusApi.deleteResource(resourceId),
    onSuccess: async () => {
      setErrorMsg(null);
      setFeedback('Removed learning resource.');
      await invalidateAll();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to remove learning resource.');
    },
  });

  const handleTopicSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (editingTopic) {
      updateTopicMutation.mutate({
        id: editingTopic.id,
        body: {
          title,
          description: description || undefined,
          weight: Number(weight),
          estimatedHours: Number(estimatedHours),
          difficulty,
          active,
        },
      });
    } else {
      createTopicMutation.mutate({
        slug,
        title,
        description: description || undefined,
        weight: Number(weight),
        estimatedHours: Number(estimatedHours),
        difficulty,
        active,
      });
    }
  };

  const handleSubtopicSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!selectedTopicId) return;
    if (editingSubtopic) {
      updateSubtopicMutation.mutate({
        id: editingSubtopic.id,
        body: {
          title: subTitle,
          description: subDesc || undefined,
          displayOrder: Number(subOrder),
          estimatedMinutes: Number(subMinutes),
          active: editingSubtopic.active,
        },
      });
    } else {
      createSubtopicMutation.mutate({
        topicId: selectedTopicId,
        body: {
          title: subTitle,
          description: subDesc || undefined,
          displayOrder: Number(subOrder),
          estimatedMinutes: Number(subMinutes),
        },
      });
    }
  };

  const handleAddTopicToMapping = () => {
    if (!addTopicToMappingId) return;
    if (mappingItems.some((m) => m.topicId === addTopicToMappingId)) {
      setErrorMsg('That canonical topic is already mapped to this domain in the selected version.');
      return;
    }
    const found = (topicsQuery.data ?? []).find((t) => t.id === addTopicToMappingId);
    if (!found) return;
    setMappingItems((prev) => [
      ...prev,
      {
        topicId: found.id,
        topicTitle: found.title,
        displayOrder: prev.length + 1,
        core: true,
      },
    ]);
    setAddTopicToMappingId('');
  };

  const selectedTopic = (topicsQuery.data ?? []).find((t) => t.id === selectedTopicId) ?? null;

  if (topicsQuery.isLoading || domainsQuery.isLoading || versionsQuery.isLoading) {
    return <LoadingState message="Loading Syllabus Builder..." />;
  }

  if (topicsQuery.isError || domainsQuery.isError || versionsQuery.isError) {
    return (
      <ErrorState
        error={topicsQuery.error || domainsQuery.error || versionsQuery.error}
        onRetry={() => {
          topicsQuery.refetch();
          domainsQuery.refetch();
          versionsQuery.refetch();
        }}
      />
    );
  }

  return (
    <div className="space-y-8">
      <div>
        <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
          <BookOpen className="h-6 w-6 text-primary" />
          Syllabus Builder (Canonical Topics &amp; Subtopics)
        </h1>
        <p className="text-sm text-muted-foreground">
          Manage canonical Level-1 topics, Level-2 subtopics, weights, and multi-domain mappings without duplication.
        </p>
      </div>

      {feedback && <Alert variant="success">{feedback}</Alert>}
      {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

      {/* Section 1: Topic Editor + Subtopic Editor */}
      <div className="grid gap-6 lg:grid-cols-5">
        <Card className="lg:col-span-2">
          <CardHeader>
            <CardTitle className="text-base">
              {editingTopic ? `Edit Topic: ${editingTopic.title}` : 'Create Canonical Main Topic'}
            </CardTitle>
            <CardDescription>Level 1 canonical topic shared across domains.</CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleTopicSubmit} className="space-y-3">
              {!editingTopic && (
                <div className="space-y-1">
                  <Label htmlFor="topic-slug">Slug</Label>
                  <Input
                    id="topic-slug"
                    value={slug}
                    onChange={(e) => setSlug(e.target.value)}
                    placeholder="e.g. system-design-basics"
                    required
                  />
                </div>
              )}
              <div className="space-y-1">
                <Label htmlFor="topic-title">Title</Label>
                <Input
                  id="topic-title"
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  required
                />
              </div>
              <div className="space-y-1">
                <Label htmlFor="topic-desc">Description</Label>
                <Textarea
                  id="topic-desc"
                  rows={2}
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div className="space-y-1">
                  <Label htmlFor="topic-weight">Weight</Label>
                  <Input
                    id="topic-weight"
                    type="number"
                    step="0.5"
                    min="0.01"
                    value={weight}
                    onChange={(e) => setWeight(e.target.value)}
                    required
                  />
                </div>
                <div className="space-y-1">
                  <Label htmlFor="topic-hours">Est. Hours</Label>
                  <Input
                    id="topic-hours"
                    type="number"
                    step="0.5"
                    min="0.1"
                    value={estimatedHours}
                    onChange={(e) => setEstimatedHours(e.target.value)}
                    required
                  />
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div className="space-y-1">
                  <Label htmlFor="topic-diff">Difficulty</Label>
                  <Select
                    id="topic-diff"
                    value={difficulty}
                    onChange={(e) =>
                      setDifficulty(e.target.value as 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED')
                    }
                  >
                    <option value="BEGINNER">BEGINNER</option>
                    <option value="INTERMEDIATE">INTERMEDIATE</option>
                    <option value="ADVANCED">ADVANCED</option>
                  </Select>
                </div>
                <div className="flex items-end pb-2">
                  <label className="flex items-center gap-2 text-sm">
                    <input
                      type="checkbox"
                      checked={active}
                      onChange={(e) => setActive(e.target.checked)}
                      className="h-4 w-4 accent-primary"
                    />
                    <span>Active</span>
                  </label>
                </div>
              </div>
              <div className="flex gap-2 pt-1">
                <Button
                  type="submit"
                  disabled={createTopicMutation.isPending || updateTopicMutation.isPending}
                >
                  <Plus className="h-4 w-4" />
                  {editingTopic ? 'Save Topic' : 'Create Topic'}
                </Button>
                {editingTopic && (
                  <Button type="button" variant="outline" onClick={resetTopicForm}>
                    Cancel
                  </Button>
                )}
              </div>
            </form>
          </CardContent>
        </Card>

        {/* Subtopic Editor for Selected Topic */}
        <Card className="lg:col-span-3">
          <CardHeader>
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <CardTitle className="text-base">Subtopic Editor (Strict Level 2)</CardTitle>
                <CardDescription>
                  Select a canonical topic to inspect or manage its subtopics.
                </CardDescription>
              </div>
              {selectedTopic && (
                <Button type="button" size="sm" variant="outline" onClick={() => startEditTopic(selectedTopic)}>
                  <Edit2 className="h-3.5 w-3.5" />
                  Edit Selected Topic
                </Button>
              )}
            </div>
            <div className="pt-2">
              <Select
                value={selectedTopicId}
                onChange={(e) => {
                  setSelectedTopicId(e.target.value);
                  setEditingSubtopic(null);
                }}
                aria-label="Select Canonical Topic"
              >
                {(topicsQuery.data ?? []).map((t) => (
                  <option key={t.id} value={t.id}>
                    {t.title} (w:{t.weight}, {t.subtopics.length} subtopics)
                  </option>
                ))}
              </Select>
            </div>
          </CardHeader>
          <CardContent className="space-y-4">
            {selectedTopic && (
              <>
                <div className="divide-y rounded-md border">
                  {selectedTopic.subtopics.length === 0 ? (
                    <p className="p-3 text-xs text-muted-foreground">
                      No subtopics yet. Add at least one active subtopic before publishing.
                    </p>
                  ) : (
                    selectedTopic.subtopics.map((s) => (
                      <div key={s.id} className="flex flex-wrap items-center justify-between gap-2 p-2.5 text-sm">
                        <div>
                          <div className="flex items-center gap-2">
                            <span className="font-mono text-xs text-muted-foreground">#{s.displayOrder}</span>
                            <span className="font-medium">{s.title}</span>
                            {!s.active && <Badge variant="secondary">Inactive</Badge>}
                          </div>
                          <p className="text-xs text-muted-foreground">{s.estimatedMinutes} min</p>
                        </div>
                        <div className="flex gap-1">
                          <Button
                            type="button"
                            size="sm"
                            variant="ghost"
                            onClick={() => {
                              setEditingSubtopic(s);
                              setSubTitle(s.title);
                              setSubDesc(s.description ?? '');
                              setSubOrder(String(s.displayOrder));
                              setSubMinutes(String(s.estimatedMinutes));
                            }}
                          >
                            Edit
                          </Button>
                          <Button
                            type="button"
                            size="sm"
                            variant="ghost"
                            className="text-destructive hover:text-destructive"
                            onClick={() => deleteSubtopicMutation.mutate(s.id)}
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </Button>
                        </div>
                      </div>
                    ))
                  )}
                </div>

                <form onSubmit={handleSubtopicSubmit} className="space-y-3 rounded-md border bg-muted/30 p-3">
                  <p className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                    {editingSubtopic ? `Edit Subtopic: ${editingSubtopic.title}` : 'Add Subtopic'}
                  </p>
                  <div className="grid gap-3 sm:grid-cols-3">
                    <div className="sm:col-span-2">
                      <Input
                        placeholder="Subtopic title"
                        value={subTitle}
                        onChange={(e) => setSubTitle(e.target.value)}
                        required
                      />
                    </div>
                    <div className="grid grid-cols-2 gap-2">
                      <Input
                        type="number"
                        min="0"
                        value={subOrder}
                        onChange={(e) => setSubOrder(e.target.value)}
                        placeholder="Order"
                        aria-label="Subtopic order"
                        required
                      />
                      <Input
                        type="number"
                        min="1"
                        value={subMinutes}
                        onChange={(e) => setSubMinutes(e.target.value)}
                        placeholder="Min"
                        aria-label="Subtopic minutes"
                        required
                      />
                    </div>
                  </div>
                  <Input
                    placeholder="Optional subtopic description"
                    value={subDesc}
                    onChange={(e) => setSubDesc(e.target.value)}
                  />
                  <div className="flex gap-2">
                    <Button type="submit" size="sm">
                      <Plus className="h-3.5 w-3.5" />
                      {editingSubtopic ? 'Update Subtopic' : 'Add Subtopic'}
                    </Button>
                    {editingSubtopic && (
                      <Button
                        type="button"
                        size="sm"
                        variant="outline"
                        onClick={() => {
                          setEditingSubtopic(null);
                          setSubTitle('');
                          setSubDesc('');
                        }}
                      >
                        Cancel
                      </Button>
                    )}
                  </div>
                </form>
              </>
            )}
          </CardContent>
        </Card>
      </div>

      {/* Section 2: Domain-Topic Canonical Mapping & Ordering */}
      <Card>
        <CardHeader>
          <CardTitle className="text-base">Domain ↔ Canonical Topic Mapping &amp; Ordering</CardTitle>
          <CardDescription>
            Link canonical topics to multiple domains for a specific syllabus version without duplicating topics.
          </CardDescription>
          <div className="grid gap-3 pt-2 sm:grid-cols-2">
            <div className="space-y-1">
              <Label>Domain</Label>
              <Select value={mappingDomainId} onChange={(e) => setMappingDomainId(e.target.value)}>
                {(domainsQuery.data ?? []).map((d) => (
                  <option key={d.id} value={d.id}>
                    {d.name}
                  </option>
                ))}
              </Select>
            </div>
            <div className="space-y-1">
              <Label>Syllabus Version</Label>
              <Select value={mappingVersionId} onChange={(e) => setMappingVersionId(e.target.value)}>
                {(versionsQuery.data ?? []).map((v) => (
                  <option key={v.id} value={v.id}>
                    {v.versionCode} ({v.status})
                  </option>
                ))}
              </Select>
            </div>
          </div>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="flex flex-wrap gap-2">
            <Select
              className="max-w-md"
              value={addTopicToMappingId}
              onChange={(e) => setAddTopicToMappingId(e.target.value)}
              aria-label="Add canonical topic to domain"
            >
              <option value="">Select canonical topic to link...</option>
              {(topicsQuery.data ?? []).map((t) => (
                <option key={t.id} value={t.id}>
                  {t.title} ({t.slug})
                </option>
              ))}
            </Select>
            <Button type="button" variant="outline" onClick={handleAddTopicToMapping}>
              <Plus className="h-4 w-4" />
              Link Topic
            </Button>
          </div>

          <div className="divide-y rounded-md border">
            {mappingItems.length === 0 ? (
              <p className="p-3 text-xs text-muted-foreground">No topics mapped to this domain in this version yet.</p>
            ) : (
              mappingItems.map((m, idx) => (
                <div key={m.topicId} className="flex flex-wrap items-center justify-between gap-3 p-3 text-sm">
                  <span className="font-medium">{m.topicTitle}</span>
                  <div className="flex flex-wrap items-center gap-3">
                    <label className="flex items-center gap-1.5 text-xs">
                      <span>Order</span>
                      <Input
                        type="number"
                        min="0"
                        className="h-8 w-20"
                        value={m.displayOrder}
                        onChange={(e) => {
                          const val = Number(e.target.value);
                          setMappingItems((prev) =>
                            prev.map((item, i) => (i === idx ? { ...item, displayOrder: val } : item))
                          );
                        }}
                      />
                    </label>
                    <label className="flex items-center gap-1.5 text-xs">
                      <input
                        type="checkbox"
                        checked={m.core}
                        onChange={(e) => {
                          const checked = e.target.checked;
                          setMappingItems((prev) =>
                            prev.map((item, i) => (i === idx ? { ...item, core: checked } : item))
                          );
                        }}
                        className="h-4 w-4 accent-primary"
                      />
                      <span>Core</span>
                    </label>
                    <Button
                      type="button"
                      size="sm"
                      variant="ghost"
                      className="text-destructive hover:text-destructive"
                      onClick={() =>
                        setMappingItems((prev) => prev.filter((item) => item.topicId !== m.topicId))
                      }
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </Button>
                  </div>
                </div>
              ))
            )}
          </div>

          <Button
            type="button"
            disabled={saveDomainMappingsMutation.isPending}
            onClick={() => saveDomainMappingsMutation.mutate()}
          >
            Save Domain Mapping &amp; Order
          </Button>
        </CardContent>
      </Card>

      {/* Section 3: Learning Resources for Selected Topic */}
      {selectedTopic && (
        <Card>
          <CardHeader>
            <CardTitle className="text-base">
              Learning Resources — {selectedTopic.title}
            </CardTitle>
            <CardDescription>
              Attach curated articles, videos, documentation, or practice links to this canonical topic.
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="divide-y rounded-md border">
              {(resourcesQuery.data ?? []).length === 0 ? (
                <p className="p-3 text-xs text-muted-foreground">No learning resources attached yet.</p>
              ) : (
                (resourcesQuery.data ?? []).map((r) => (
                  <div key={r.id} className="flex flex-wrap items-center justify-between gap-2 p-2.5 text-xs">
                    <div>
                      <p className="font-medium text-foreground">
                        {r.displayOrder}. {r.title}
                      </p>
                      <p className="text-[11px] text-muted-foreground">
                        {r.resourceType} · {r.difficulty} · {r.url}
                      </p>
                    </div>
                    <Button
                      type="button"
                      size="sm"
                      variant="ghost"
                      className="text-destructive hover:text-destructive"
                      onClick={() => deleteResourceMutation.mutate(r.id)}
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </Button>
                  </div>
                ))
              )}
            </div>

            <form
              onSubmit={(e) => {
                e.preventDefault();
                createResourceMutation.mutate();
              }}
              className="grid gap-3 border-t pt-3 sm:grid-cols-2 lg:grid-cols-5"
            >
              <Input
                placeholder="Resource title"
                aria-label="Resource title"
                value={resTitle}
                onChange={(e) => setResTitle(e.target.value)}
                required
              />
              <Input
                placeholder="https://..."
                aria-label="Resource URL"
                value={resUrl}
                onChange={(e) => setResUrl(e.target.value)}
                required
              />
              <Select
                aria-label="Resource type"
                value={resType}
                onChange={(e) =>
                  setResType(e.target.value as 'ARTICLE' | 'VIDEO' | 'DOCUMENTATION' | 'PRACTICE' | 'NOTES')
                }
              >
                <option value="ARTICLE">Article</option>
                <option value="VIDEO">Video</option>
                <option value="DOCUMENTATION">Documentation</option>
                <option value="PRACTICE">Practice</option>
                <option value="NOTES">Notes</option>
              </Select>
              <Select
                aria-label="Resource difficulty"
                value={resDifficulty}
                onChange={(e) =>
                  setResDifficulty(e.target.value as 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED')
                }
              >
                <option value="BEGINNER">Beginner</option>
                <option value="INTERMEDIATE">Intermediate</option>
                <option value="ADVANCED">Advanced</option>
              </Select>
              <div className="flex gap-2">
                <Input
                  type="number"
                  min="1"
                  aria-label="Resource order"
                  value={resOrder}
                  onChange={(e) => setResOrder(e.target.value)}
                  className="w-16"
                />
                <Button type="submit" size="sm" disabled={createResourceMutation.isPending}>
                  <Plus className="h-3.5 w-3.5" />
                  Add
                </Button>
              </div>
            </form>
          </CardContent>
        </Card>
      )}
    </div>
  );
}
