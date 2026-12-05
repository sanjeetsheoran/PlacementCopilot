import { useRef, useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { Download, FileText, Star, Trash2, UploadCloud } from 'lucide-react';
import { resumeApi } from '@/features/resume/resumeApi';
import { ApiClientError } from '@/lib/apiClient';
import { Alert } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { cn } from '@/lib/utils';
import type { ResumeSummaryDto } from '@/types/api';

const MAX_SIZE_BYTES = 5 * 1024 * 1024;

export function ResumeManagerPanel({
  resumes,
  selectedResumeId,
  onSelectResume,
}: {
  resumes: ResumeSummaryDto[];
  selectedResumeId: string | null;
  onSelectResume: (resumeId: string | null) => void;
}) {
  const queryClient = useQueryClient();
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [dragging, setDragging] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const invalidateResumes = async () => {
    await queryClient.invalidateQueries({ queryKey: ['resumes'] });
  };

  const uploadMutation = useMutation({
    mutationFn: (file: File) => resumeApi.uploadResume(file),
    onSuccess: async (created) => {
      setErrorMsg(null);
      onSelectResume(created.id);
      await invalidateResumes();
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to upload resume');
    },
  });

  const setPrimaryMutation = useMutation({
    mutationFn: (resumeId: string) => resumeApi.setPrimary(resumeId),
    onSuccess: async () => {
      setErrorMsg(null);
      await invalidateResumes();
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Could not update primary resume');
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (resumeId: string) => resumeApi.deleteResume(resumeId),
    onSuccess: async (_, deletedId) => {
      setErrorMsg(null);
      if (selectedResumeId === deletedId) {
        onSelectResume(null);
      }
      await invalidateResumes();
    },
    onError: (err) => {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Failed to delete resume');
    },
  });

  const handleFilePicked = (file: File | undefined | null) => {
    if (!file) return;
    if (file.size === 0) {
      setErrorMsg('Selected file is empty.');
      return;
    }
    if (file.size > MAX_SIZE_BYTES) {
      setErrorMsg('File exceeds the maximum allowed size of 5 MB.');
      return;
    }
    const lowerName = file.name.toLowerCase();
    if (!lowerName.endsWith('.pdf') && !lowerName.endsWith('.docx')) {
      setErrorMsg('Only .pdf and .docx resumes are supported.');
      return;
    }
    uploadMutation.mutate(file);
  };

  const handleDownload = async (resume: ResumeSummaryDto) => {
    try {
      setErrorMsg(null);
      const blob = await resumeApi.downloadResumeBlob(resume.id);
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement('a');
      anchor.href = url;
      anchor.download = resume.originalFilename;
      document.body.appendChild(anchor);
      anchor.click();
      anchor.remove();
      URL.revokeObjectURL(url);
    } catch {
      setErrorMsg('Could not download resume file.');
    }
  };

  return (
    <Card className="h-fit">
      <CardHeader className="pb-3">
        <CardTitle className="flex items-center gap-2 text-base">
          <FileText className="h-4 w-4 text-primary" />
          Uploaded Resumes
        </CardTitle>
        <CardDescription className="text-xs">
          PDF or DOCX up to 5 MB. Magic-byte verified and stored privately.
        </CardDescription>
      </CardHeader>

      <CardContent className="space-y-4">
        {errorMsg && <Alert variant="destructive">{errorMsg}</Alert>}

        {/* Upload Dropzone */}
        <div
          onDragOver={(e) => {
            e.preventDefault();
            setDragging(true);
          }}
          onDragLeave={() => setDragging(false)}
          onDrop={(e) => {
            e.preventDefault();
            setDragging(false);
            handleFilePicked(e.dataTransfer.files?.[0]);
          }}
          className={cn(
            'flex flex-col items-center justify-center rounded-lg border-2 border-dashed p-5 text-center transition-colors',
            dragging ? 'border-primary bg-primary/5' : 'border-muted-foreground/25 hover:border-primary/50'
          )}
        >
          <UploadCloud className="mb-2 h-6 w-6 text-primary" />
          <p className="text-xs font-medium">Drag &amp; drop PDF/DOCX or choose file</p>
          <p className="mt-0.5 text-[11px] text-muted-foreground">Max 5 MB &middot; Automatic text extraction</p>
          <input
            ref={fileInputRef}
            type="file"
            aria-label="Upload resume file"
            accept=".pdf,.docx,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            className="sr-only"
            onChange={(e) => {
              handleFilePicked(e.target.files?.[0]);
              e.target.value = '';
            }}
          />
          <Button
            type="button"
            size="sm"
            variant="outline"
            className="mt-3"
            disabled={uploadMutation.isPending}
            onClick={() => fileInputRef.current?.click()}
          >
            {uploadMutation.isPending ? 'Uploading...' : 'Select Resume File'}
          </Button>
        </div>

        {/* Resume List */}
        {resumes.length === 0 ? (
          <p className="text-xs text-muted-foreground">
            No resumes uploaded yet. Upload your first resume to run ATS &amp; JD analysis.
          </p>
        ) : (
          <div className="space-y-2">
            {resumes.map((r) => {
              const isSelected = selectedResumeId === r.id;
              return (
                <div
                  key={r.id}
                  className={cn(
                    'rounded-md border p-3 transition-colors',
                    isSelected ? 'border-primary bg-primary/5' : 'hover:bg-muted/40'
                  )}
                >
                  <button
                    type="button"
                    onClick={() => onSelectResume(r.id)}
                    className="w-full text-left"
                  >
                    <div className="flex items-start justify-between gap-2">
                      <span className="truncate text-sm font-medium">{r.originalFilename}</span>
                      {r.primary && (
                        <Badge variant="success" className="shrink-0 text-[10px]">
                          Primary
                        </Badge>
                      )}
                    </div>
                    <p className="mt-0.5 text-[11px] text-muted-foreground">
                      {Math.max(1, Math.round(r.fileSizeBytes / 1024))} KB &middot; {r.textLength} chars extracted
                    </p>
                  </button>

                  <div className="mt-2.5 flex flex-wrap gap-1.5">
                    {!r.primary && (
                      <Button
                        type="button"
                        size="sm"
                        variant="ghost"
                        onClick={() => setPrimaryMutation.mutate(r.id)}
                        disabled={setPrimaryMutation.isPending}
                      >
                        <Star className="h-3.5 w-3.5" />
                        Set Primary
                      </Button>
                    )}
                    <Button
                      type="button"
                      size="sm"
                      variant="ghost"
                      onClick={() => handleDownload(r)}
                      aria-label={`Download ${r.originalFilename}`}
                    >
                      <Download className="h-3.5 w-3.5" />
                      Download
                    </Button>
                    <Button
                      type="button"
                      size="sm"
                      variant="ghost"
                      onClick={() => deleteMutation.mutate(r.id)}
                      disabled={deleteMutation.isPending}
                      aria-label={`Delete ${r.originalFilename}`}
                    >
                      <Trash2 className="h-3.5 w-3.5 text-destructive" />
                    </Button>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </CardContent>
    </Card>
  );
}
