import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Save, Sliders } from 'lucide-react';
import { adminPlatformApi } from '@/features/admin/adminPlatformApi';
import { ApiClientError } from '@/lib/apiClient';
import { ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Textarea } from '@/components/ui/form-controls';
import type { AiConfigDto } from '@/types/api';

interface ConfigDraft {
  modelName: string;
  fallbackModelName: string;
  temperature: string;
  maxOutputTokens: string;
  dailyUserLimit: string;
  systemPromptOverride: string;
  enabled: boolean;
}

export function AdminAiConfigsPage() {
  const queryClient = useQueryClient();
  const [drafts, setDrafts] = useState<Record<string, ConfigDraft>>({});
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const configsQuery = useQuery({
    queryKey: ['admin', 'ai-configs'],
    queryFn: adminPlatformApi.listAiConfigs,
  });

  useEffect(() => {
    if (configsQuery.data) {
      const next: Record<string, ConfigDraft> = {};
      for (const c of configsQuery.data) {
        next[c.featureKey] = {
          modelName: c.modelName,
          fallbackModelName: c.fallbackModelName ?? '',
          temperature: String(c.temperature),
          maxOutputTokens: String(c.maxOutputTokens),
          dailyUserLimit: String(c.dailyUserLimit),
          systemPromptOverride: c.systemPromptOverride ?? '',
          enabled: c.enabled,
        };
      }
      setDrafts(next);
    }
  }, [configsQuery.data]);

  const updateMutation = useMutation({
    mutationFn: ({ featureKey, draft }: { featureKey: string; draft: ConfigDraft }) =>
      adminPlatformApi.updateAiConfig(featureKey, {
        modelName: draft.modelName.trim(),
        fallbackModelName: draft.fallbackModelName.trim() || null,
        temperature: Number(draft.temperature),
        maxOutputTokens: Number(draft.maxOutputTokens),
        dailyUserLimit: Number(draft.dailyUserLimit),
        systemPromptOverride: draft.systemPromptOverride.trim() || null,
        enabled: draft.enabled,
      }),
    onSuccess: async (saved) => {
      setErrorMsg(null);
      setFeedback(`Updated AI config for ${saved.featureKey} and recorded audit log.`);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['admin', 'ai-configs'] }),
        queryClient.invalidateQueries({ queryKey: ['admin', 'audit-logs'] }),
      ]);
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to save AI configuration.');
    },
  });

  const patchDraft = (featureKey: string, patch: Partial<ConfigDraft>) => {
    setDrafts((prev) => ({
      ...prev,
      [featureKey]: {
        ...prev[featureKey],
        ...patch,
      },
    }));
  };

  if (configsQuery.isLoading) {
    return <LoadingState message="Loading AI feature configurations..." />;
  }

  if (configsQuery.isError) {
    return <ErrorState error={configsQuery.error} onRetry={() => configsQuery.refetch()} />;
  }

  const configs: AiConfigDto[] = configsQuery.data ?? [];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
          <Sliders className="h-6 w-6 text-primary" />
          AI Configuration Manager
        </h1>
        <p className="text-sm text-muted-foreground">
          Control Gemini model routing, token limits, temperature, system prompt overrides, and per-user daily quotas.
        </p>
      </div>

      {feedback && <Alert variant="success">{feedback}</Alert>}
      {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

      <div className="grid gap-4 lg:grid-cols-2">
        {configs.map((cfg) => {
          const d = drafts[cfg.featureKey];
          if (!d) return null;
          return (
            <Card key={cfg.id}>
              <CardHeader className="pb-3">
                <div className="flex items-center justify-between gap-2">
                  <div>
                    <CardTitle className="text-base">{cfg.featureKey}</CardTitle>
                    <CardDescription className="text-xs">
                      Updated {new Date(cfg.updatedAt).toLocaleString()}
                    </CardDescription>
                  </div>
                  <label className="flex cursor-pointer items-center gap-2 text-xs font-medium">
                    <input
                      type="checkbox"
                      aria-label={`Enable ${cfg.featureKey}`}
                      checked={d.enabled}
                      onChange={(e) => patchDraft(cfg.featureKey, { enabled: e.target.checked })}
                      className="h-4 w-4 accent-primary"
                    />
                    <Badge variant={d.enabled ? 'success' : 'secondary'}>
                      {d.enabled ? 'Enabled' : 'Disabled'}
                    </Badge>
                  </label>
                </div>
              </CardHeader>
              <CardContent className="space-y-3 text-xs">
                <div className="grid gap-3 sm:grid-cols-2">
                  <div className="space-y-1">
                    <Label htmlFor={`model-${cfg.featureKey}`}>Model Name</Label>
                    <Input
                      id={`model-${cfg.featureKey}`}
                      value={d.modelName}
                      onChange={(e) => patchDraft(cfg.featureKey, { modelName: e.target.value })}
                    />
                  </div>
                  <div className="space-y-1">
                    <Label htmlFor={`fallback-${cfg.featureKey}`}>Fallback Model</Label>
                    <Input
                      id={`fallback-${cfg.featureKey}`}
                      value={d.fallbackModelName}
                      onChange={(e) => patchDraft(cfg.featureKey, { fallbackModelName: e.target.value })}
                    />
                  </div>
                </div>

                <div className="grid gap-3 sm:grid-cols-3">
                  <div className="space-y-1">
                    <Label htmlFor={`temp-${cfg.featureKey}`}>Temperature</Label>
                    <Input
                      id={`temp-${cfg.featureKey}`}
                      type="number"
                      step="0.05"
                      min="0"
                      max="2"
                      value={d.temperature}
                      onChange={(e) => patchDraft(cfg.featureKey, { temperature: e.target.value })}
                    />
                  </div>
                  <div className="space-y-1">
                    <Label htmlFor={`tokens-${cfg.featureKey}`}>Max Output Tokens</Label>
                    <Input
                      id={`tokens-${cfg.featureKey}`}
                      type="number"
                      min="128"
                      max="16384"
                      value={d.maxOutputTokens}
                      onChange={(e) => patchDraft(cfg.featureKey, { maxOutputTokens: e.target.value })}
                    />
                  </div>
                  <div className="space-y-1">
                    <Label htmlFor={`limit-${cfg.featureKey}`}>Daily User Quota</Label>
                    <Input
                      id={`limit-${cfg.featureKey}`}
                      type="number"
                      min="1"
                      max="10000"
                      value={d.dailyUserLimit}
                      onChange={(e) => patchDraft(cfg.featureKey, { dailyUserLimit: e.target.value })}
                    />
                  </div>
                </div>

                <div className="space-y-1">
                  <Label htmlFor={`prompt-${cfg.featureKey}`}>System Prompt Override (Optional)</Label>
                  <Textarea
                    id={`prompt-${cfg.featureKey}`}
                    rows={2}
                    placeholder="Optional domain guidance appended cleanly..."
                    value={d.systemPromptOverride}
                    onChange={(e) => patchDraft(cfg.featureKey, { systemPromptOverride: e.target.value })}
                  />
                </div>

                <div className="flex justify-end">
                  <Button
                    type="button"
                    size="sm"
                    disabled={updateMutation.isPending}
                    onClick={() => updateMutation.mutate({ featureKey: cfg.featureKey, draft: d })}
                  >
                    <Save className="h-3.5 w-3.5" />
                    Save {cfg.featureKey}
                  </Button>
                </div>
              </CardContent>
            </Card>
          );
        })}
      </div>
    </div>
  );
}
