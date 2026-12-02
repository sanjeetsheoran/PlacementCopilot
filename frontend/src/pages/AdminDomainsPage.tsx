import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Edit2, Plus, Power, Shield } from 'lucide-react';
import { adminSyllabusApi } from '@/features/admin/adminSyllabusApi';
import { ApiClientError } from '@/lib/apiClient';
import { ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Textarea } from '@/components/ui/form-controls';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import type { AdminDomainDto } from '@/types/api';

export function AdminDomainsPage() {
  const queryClient = useQueryClient();
  const [editing, setEditing] = useState<AdminDomainDto | null>(null);

  const [slug, setSlug] = useState('');
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [mandatory, setMandatory] = useState(false);
  const [weight, setWeight] = useState('1.25');
  const [displayOrder, setDisplayOrder] = useState('10');
  const [active, setActive] = useState(true);

  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const domainsQuery = useQuery({
    queryKey: ['admin', 'domains'],
    queryFn: adminSyllabusApi.listDomains,
  });

  const resetForm = () => {
    setEditing(null);
    setSlug('');
    setName('');
    setDescription('');
    setMandatory(false);
    setWeight('1.25');
    setDisplayOrder('10');
    setActive(true);
  };

  const populateForEdit = (d: AdminDomainDto) => {
    setEditing(d);
    setSlug(d.slug);
    setName(d.name);
    setDescription(d.description);
    setMandatory(d.mandatory);
    setWeight(String(d.defaultReadinessWeight));
    setDisplayOrder(String(d.displayOrder));
    setActive(d.active);
    setFeedback(null);
    setErrorMsg(null);
  };

  const invalidate = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['admin', 'domains'] }),
      queryClient.invalidateQueries({ queryKey: ['domains'] }),
    ]);
  };

  const createMutation = useMutation({
    mutationFn: adminSyllabusApi.createDomain,
    onSuccess: async (created) => {
      setErrorMsg(null);
      setFeedback(`Created domain "${created.name}".`);
      resetForm();
      await invalidate();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to create domain.');
    },
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, body }: { id: string; body: Parameters<typeof adminSyllabusApi.updateDomain>[1] }) =>
      adminSyllabusApi.updateDomain(id, body),
    onSuccess: async (updated) => {
      setErrorMsg(null);
      setFeedback(`Updated domain "${updated.name}".`);
      resetForm();
      await invalidate();
    },
    onError: (err) => {
      setFeedback(null);
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to update domain.');
    },
  });

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (editing) {
      updateMutation.mutate({
        id: editing.id,
        body: {
          name,
          description,
          mandatory,
          defaultReadinessWeight: Number(weight),
          displayOrder: Number(displayOrder),
          active,
        },
      });
    } else {
      createMutation.mutate({
        slug,
        name,
        description,
        mandatory,
        defaultReadinessWeight: Number(weight),
        displayOrder: Number(displayOrder),
        active,
      });
    }
  };

  const toggleActive = (d: AdminDomainDto) => {
    updateMutation.mutate({
      id: d.id,
      body: {
        name: d.name,
        description: d.description,
        mandatory: d.mandatory,
        defaultReadinessWeight: d.defaultReadinessWeight,
        displayOrder: d.displayOrder,
        active: !d.active,
      },
    });
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
          <Shield className="h-6 w-6 text-primary" />
          Admin Domain Management
        </h1>
        <p className="text-sm text-muted-foreground">
          Create, edit, reorder, activate, and deactivate career domains.
        </p>
      </div>

      {feedback && <Alert variant="success">{feedback}</Alert>}
      {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

      <div className="grid gap-6 lg:grid-cols-5">
        <Card className="lg:col-span-2">
          <CardHeader>
            <CardTitle className="text-base">{editing ? `Edit: ${editing.name}` : 'Create New Domain'}</CardTitle>
            <CardDescription>
              {editing ? 'Update domain metadata and activation state.' : 'Add a new career track.'}
            </CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSubmit} className="space-y-4">
              {!editing && (
                <div className="space-y-1.5">
                  <Label htmlFor="domain-slug">Slug</Label>
                  <Input
                    id="domain-slug"
                    value={slug}
                    onChange={(e) => setSlug(e.target.value)}
                    placeholder="e.g. system-design"
                    required
                  />
                </div>
              )}

              <div className="space-y-1.5">
                <Label htmlFor="domain-name">Domain Name</Label>
                <Input
                  id="domain-name"
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="e.g. Distributed Systems"
                  required
                />
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="domain-desc">Description</Label>
                <Textarea
                  id="domain-desc"
                  rows={3}
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  required
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div className="space-y-1.5">
                  <Label htmlFor="domain-weight">Default Weight</Label>
                  <Input
                    id="domain-weight"
                    type="number"
                    step="0.05"
                    min="0.01"
                    value={weight}
                    onChange={(e) => setWeight(e.target.value)}
                    required
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="domain-order">Display Order</Label>
                  <Input
                    id="domain-order"
                    type="number"
                    min="0"
                    value={displayOrder}
                    onChange={(e) => setDisplayOrder(e.target.value)}
                    required
                  />
                </div>
              </div>

              <div className="flex flex-wrap gap-4 text-sm">
                <label className="flex items-center gap-2">
                  <input
                    type="checkbox"
                    checked={active}
                    onChange={(e) => setActive(e.target.checked)}
                    className="h-4 w-4 accent-primary"
                  />
                  <span>Active</span>
                </label>
                <label className="flex items-center gap-2">
                  <input
                    type="checkbox"
                    checked={mandatory}
                    onChange={(e) => setMandatory(e.target.checked)}
                    className="h-4 w-4 accent-primary"
                  />
                  <span>Mandatory</span>
                </label>
              </div>

              <div className="flex gap-2">
                <Button type="submit" disabled={createMutation.isPending || updateMutation.isPending}>
                  <Plus className="h-4 w-4" />
                  {editing ? 'Save Changes' : 'Create Domain'}
                </Button>
                {editing && (
                  <Button type="button" variant="outline" onClick={resetForm}>
                    Cancel
                  </Button>
                )}
              </div>
            </form>
          </CardContent>
        </Card>

        <div className="space-y-3 lg:col-span-3">
          {domainsQuery.isLoading && <LoadingState message="Loading domains..." />}
          {domainsQuery.isError && (
            <ErrorState error={domainsQuery.error} onRetry={() => domainsQuery.refetch()} />
          )}
          {domainsQuery.data?.map((d) => (
            <Card key={d.id}>
              <CardContent className="flex flex-wrap items-start justify-between gap-4 pt-5">
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-semibold">{d.name}</span>
                    <Badge variant={d.active ? 'success' : 'secondary'}>
                      {d.active ? 'Active' : 'Inactive'}
                    </Badge>
                    {d.mandatory && <Badge variant="default">Mandatory</Badge>}
                  </div>
                  <p className="font-mono text-xs text-muted-foreground">
                    {d.slug} · Order #{d.displayOrder} · Weight {d.defaultReadinessWeight}x
                  </p>
                  <p className="text-xs text-muted-foreground">{d.description}</p>
                </div>
                <div className="flex gap-2">
                  <Button type="button" size="sm" variant="outline" onClick={() => populateForEdit(d)}>
                    <Edit2 className="h-3.5 w-3.5" />
                    Edit
                  </Button>
                  {!d.mandatory && (
                    <Button
                      type="button"
                      size="sm"
                      variant={d.active ? 'ghost' : 'secondary'}
                      onClick={() => toggleActive(d)}
                    >
                      <Power className="h-3.5 w-3.5" />
                      {d.active ? 'Deactivate' : 'Activate'}
                    </Button>
                  )}
                </div>
              </CardContent>
            </Card>
          ))}
        </div>
      </div>
    </div>
  );
}
