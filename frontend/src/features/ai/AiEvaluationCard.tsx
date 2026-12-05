import { CheckCircle2, AlertTriangle, HelpCircle, Sparkles } from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { ProgressBar } from '@/components/shared/ProgressBar';
import type { AiEvaluationDto } from '@/types/api';

export function AiEvaluationCard({ evaluation }: { evaluation: AiEvaluationDto }) {
  const scoreVariant =
    evaluation.overallScore >= 80
      ? 'success'
      : evaluation.overallScore >= 55
        ? 'warning'
        : 'destructive';

  const rubricItems = [
    { label: 'Accuracy', value: evaluation.rubricScores.accuracy },
    { label: 'Completeness', value: evaluation.rubricScores.completeness },
    { label: 'Clarity', value: evaluation.rubricScores.clarity },
    { label: 'Depth', value: evaluation.rubricScores.depth },
  ];

  return (
    <Card className="border-primary/20">
      <CardHeader className="pb-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <CardTitle className="flex items-center gap-2 text-base">
            <Sparkles className="h-4 w-4 text-primary" />
            Structured Answer Evaluation
          </CardTitle>
          <div className="flex items-center gap-2">
            <Badge variant={scoreVariant} className="font-mono text-sm">
              {Math.round(evaluation.overallScore)} / 100
            </Badge>
            <Badge variant="outline" className="text-xs">
              {evaluation.modelUsed}
            </Badge>
          </div>
        </div>
      </CardHeader>

      <CardContent className="space-y-4">
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {rubricItems.map((item) => (
            <div key={item.label} className="space-y-1 rounded-md border p-2.5">
              <div className="flex items-center justify-between text-xs">
                <span className="font-medium text-muted-foreground">{item.label}</span>
                <span className="font-mono font-semibold">{item.value}/25</span>
              </div>
              <ProgressBar value={(item.value / 25) * 100} label={item.label} />
            </div>
          ))}
        </div>

        <div className="grid gap-4 md:grid-cols-2">
          <div className="space-y-1.5 rounded-md border border-emerald-500/20 bg-emerald-500/5 p-3">
            <p className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-emerald-700 dark:text-emerald-400">
              <CheckCircle2 className="h-3.5 w-3.5" />
              Strengths
            </p>
            <ul className="list-disc space-y-1 pl-4 text-xs text-foreground">
              {evaluation.strengths.map((s, idx) => (
                <li key={idx}>{s}</li>
              ))}
            </ul>
          </div>

          <div className="space-y-1.5 rounded-md border border-amber-500/20 bg-amber-500/5 p-3">
            <p className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-amber-700 dark:text-amber-400">
              <AlertTriangle className="h-3.5 w-3.5" />
              Gaps to Close
            </p>
            {evaluation.gaps.length === 0 ? (
              <p className="text-xs text-muted-foreground">No critical conceptual gaps detected.</p>
            ) : (
              <ul className="list-disc space-y-1 pl-4 text-xs text-foreground">
                {evaluation.gaps.map((g, idx) => (
                  <li key={idx}>{g}</li>
                ))}
              </ul>
            )}
          </div>
        </div>

        <div className="space-y-2 rounded-md bg-muted/40 p-3 text-xs">
          <div>
            <span className="font-semibold text-foreground">Ideal Answer Outline: </span>
            <span className="text-muted-foreground">{evaluation.idealAnswerOutline}</span>
          </div>
          <div className="flex items-start gap-1.5 pt-1 text-primary">
            <HelpCircle className="mt-0.5 h-3.5 w-3.5 shrink-0" />
            <span>
              <strong>Follow-up Probe:</strong> {evaluation.followUpQuestion}
            </span>
          </div>
        </div>
      </CardContent>
    </Card>
  );
}
