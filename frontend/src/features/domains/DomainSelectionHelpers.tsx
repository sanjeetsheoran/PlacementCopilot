import { EmptyState } from '@/components/shared/AsyncBoundary';

export function AsyncBoundaryEmptyNotice() {
  return (
    <EmptyState
      title="No career specialization domains available"
      description="Ask an administrator to activate career domains in Admin Syllabus Builder."
    />
  );
}
