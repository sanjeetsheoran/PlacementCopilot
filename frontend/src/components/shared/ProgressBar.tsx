import { cn } from '@/lib/utils';

export function ProgressBar({
  value,
  className,
  indicatorClassName,
  label,
}: {
  value: number;
  className?: string;
  indicatorClassName?: string;
  label?: string;
}) {
  const clamped = Math.max(0, Math.min(100, Number(value) || 0));
  return (
    <div
      className={cn('h-2 w-full overflow-hidden rounded-full bg-black/10 dark:bg-white/10', className)}
      role="progressbar"
      aria-valuenow={Math.round(clamped)}
      aria-valuemin={0}
      aria-valuemax={100}
      aria-label={label || 'Progress'}
    >
      <div
        className={cn('h-full rounded-full bg-[#7f2238] transition-all duration-300 dark:bg-rose-400', indicatorClassName)}
        style={{ width: `${clamped}%` }}
      />
    </div>
  );
}
