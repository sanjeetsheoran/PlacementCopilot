import { useEffect, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Briefcase, FileText, History, Sparkles } from 'lucide-react';
import { resumeApi } from '@/features/resume/resumeApi';
import { ResumeManagerPanel } from '@/features/resume/ResumeManagerPanel';
import { AtsAnalyzerView } from '@/features/resume/AtsAnalyzerView';
import { JdMatcherView } from '@/features/resume/JdMatcherView';
import { ErrorState, LoadingState } from '@/components/shared/AsyncBoundary';
import { Badge } from '@/components/ui/badge';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { cn } from '@/lib/utils';

type ResumeTab = 'ats' | 'jd';

export function ResumesPage() {
  const [selectedResumeId, setSelectedResumeId] = useState<string | null>(null);
  const [activeTab, setActiveTab] = useState<ResumeTab>('ats');
  const [selectedAtsId, setSelectedAtsId] = useState<string | null>(null);
  const [selectedJdMatchId, setSelectedJdMatchId] = useState<string | null>(null);

  const resumesQuery = useQuery({
    queryKey: ['resumes'],
    queryFn: resumeApi.listResumes,
  });

  const analysesHistoryQuery = useQuery({
    queryKey: ['resumes', 'analyses'],
    queryFn: resumeApi.listAnalysisHistory,
    retry: false,
  });

  const resumes = resumesQuery.data ?? [];
  const analysisHistory = analysesHistoryQuery.data ?? [];

  useEffect(() => {
    if (resumes.length === 0) {
      if (selectedResumeId !== null) setSelectedResumeId(null);
      return;
    }
    const stillExists = selectedResumeId && resumes.some((r) => r.id === selectedResumeId);
    if (!stillExists) {
      const primary = resumes.find((r) => r.primary) ?? resumes[0];
      setSelectedResumeId(primary.id);
    }
  }, [resumes, selectedResumeId]);

  const detailQuery = useQuery({
    queryKey: ['resumes', 'detail', selectedResumeId],
    queryFn: () => resumeApi.getResumeDetail(selectedResumeId!),
    enabled: Boolean(selectedResumeId),
  });

  if (resumesQuery.isLoading) {
    return <LoadingState message="Loading your resumes..." />;
  }

  if (resumesQuery.isError) {
    return (
      <ErrorState
        error={resumesQuery.error}
        fallbackMessage="Could not load resumes."
        onRetry={() => resumesQuery.refetch()}
      />
    );
  }

  const detail = detailQuery.data;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="flex items-center gap-2 text-2xl font-bold tracking-tight">
          <FileText className="h-6 w-6 text-primary" />
          Resume Analyzer &amp; JD Matcher
        </h1>
        <p className="text-sm text-muted-foreground">
          Upload PDF/DOCX resumes securely, inspect extracted text, run ATS audits, and map JD skill gaps to your syllabus.
        </p>
      </div>

      <div className="grid gap-6 lg:grid-cols-[320px_1fr]">
        <ResumeManagerPanel
          resumes={resumes}
          selectedResumeId={selectedResumeId}
          onSelectResume={setSelectedResumeId}
        />

        <div className="space-y-4">
          {!selectedResumeId ? (
            <Card>
              <CardContent className="flex min-h-[240px] flex-col items-center justify-center p-8 text-center">
                <FileText className="mb-2 h-8 w-8 text-muted-foreground" />
                <p className="text-sm font-medium">Upload or select a resume to get started</p>
                <p className="mt-1 text-xs text-muted-foreground">
                  Your primary resume will automatically be selected for ATS scoring and JD matching.
                </p>
              </CardContent>
            </Card>
          ) : detailQuery.isLoading ? (
            <LoadingState message="Loading resume text and saved analyses..." />
          ) : detailQuery.isError ? (
            <ErrorState
              error={detailQuery.error}
              fallbackMessage="Could not load resume details."
              onRetry={() => detailQuery.refetch()}
            />
          ) : detail ? (
            <>
              <div className="flex flex-wrap gap-2 border-b pb-3" role="tablist" aria-label="Resume Tools">
                <button
                  type="button"
                  role="tab"
                  aria-selected={activeTab === 'ats'}
                  onClick={() => setActiveTab('ats')}
                  className={cn(
                    'inline-flex items-center gap-2 rounded-md px-3 py-1.5 text-sm font-medium transition-colors',
                    activeTab === 'ats'
                      ? 'bg-primary text-primary-foreground'
                      : 'bg-muted/50 text-muted-foreground hover:bg-muted hover:text-foreground'
                  )}
                >
                  <Sparkles className="h-4 w-4" />
                  ATS Resume Analyzer
                </button>
                <button
                  type="button"
                  role="tab"
                  aria-selected={activeTab === 'jd'}
                  onClick={() => setActiveTab('jd')}
                  className={cn(
                    'inline-flex items-center gap-2 rounded-md px-3 py-1.5 text-sm font-medium transition-colors',
                    activeTab === 'jd'
                      ? 'bg-primary text-primary-foreground'
                      : 'bg-muted/50 text-muted-foreground hover:bg-muted hover:text-foreground'
                  )}
                >
                  <Briefcase className="h-4 w-4" />
                  Resume-JD Matcher
                </button>
              </div>

              {activeTab === 'ats' ? (
                <AtsAnalyzerView
                  resumeId={detail.summary.id}
                  resumeName={detail.summary.originalFilename}
                  savedAnalyses={detail.atsAnalyses}
                  selectedAnalysisId={selectedAtsId}
                />
              ) : (
                <JdMatcherView
                  resumeId={detail.summary.id}
                  resumeName={detail.summary.originalFilename}
                  savedMatches={detail.jdMatches}
                  selectedMatchId={selectedJdMatchId}
                />
              )}

              {analysisHistory.length > 0 && (
                <Card data-testid="resume-analysis-history">
                  <CardHeader className="pb-2">
                    <CardTitle className="flex items-center gap-1.5 text-sm">
                      <History className="h-4 w-4 text-primary" />
                      Saved Analysis History
                    </CardTitle>
                  </CardHeader>
                  <CardContent className="grid gap-2 sm:grid-cols-2">
                    {analysisHistory.slice(0, 6).map((item) => {
                      const isSelected =
                        item.resumeId === selectedResumeId &&
                        ((item.analysisType === 'GENERAL_REVIEW' &&
                          activeTab === 'ats' &&
                          selectedAtsId === item.id) ||
                          (item.analysisType === 'JD_MATCH' &&
                            activeTab === 'jd' &&
                            selectedJdMatchId === item.id));
                      return (
                        <button
                          key={item.id}
                          type="button"
                          onClick={() => {
                            setSelectedResumeId(item.resumeId);
                            if (item.analysisType === 'GENERAL_REVIEW') {
                              setActiveTab('ats');
                              setSelectedAtsId(item.id);
                            } else {
                              setActiveTab('jd');
                              setSelectedJdMatchId(item.id);
                            }
                          }}
                          className={cn(
                            'flex items-center justify-between gap-2 rounded-md border p-2.5 text-left text-xs transition-colors hover:border-primary',
                            isSelected && 'border-primary bg-primary/5'
                          )}
                        >
                          <div className="min-w-0">
                            <p className="truncate font-medium">
                              {item.analysisType === 'JD_MATCH'
                                ? `${item.companyName || 'JD Match'} · ${item.targetRole || item.resumeFilename}`
                                : `ATS Review · ${item.targetRole || item.resumeFilename}`}
                            </p>
                            <p className="truncate text-[11px] text-muted-foreground">
                              {item.resumeFilename} · {new Date(item.createdAt).toLocaleDateString()}
                            </p>
                          </div>
                          <Badge variant="outline" className="shrink-0 font-mono text-[11px]">
                            {item.analysisType === 'JD_MATCH' && item.matchPercentage != null
                              ? `${item.matchPercentage}%`
                              : `${item.overallScore}/100`}
                          </Badge>
                        </button>
                      );
                    })}
                  </CardContent>
                </Card>
              )}

              <Card>
                <CardHeader className="pb-2">
                  <CardTitle className="text-sm">Extracted Plain-Text Preview</CardTitle>
                </CardHeader>
                <CardContent>
                  <pre className="max-h-48 overflow-y-auto whitespace-pre-wrap rounded bg-muted/40 p-3 font-mono text-[11px] text-muted-foreground">
                    {detail.extractedTextPreview}
                  </pre>
                </CardContent>
              </Card>
            </>
          ) : null}
        </div>
      </div>
    </div>
  );
}
