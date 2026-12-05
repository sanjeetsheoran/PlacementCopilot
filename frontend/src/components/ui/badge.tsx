import type { HTMLAttributes } from 'react';
import { cva, type VariantProps } from 'class-variance-authority';
import { cn } from '@/lib/utils';

const badgeVariants = cva(
  'inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium transition-colors',
  {
    variants: {
      variant: {
        default: 'border-indigo-400/30 bg-indigo-500/15 text-indigo-300',
        secondary: 'border-white/10 bg-white/10 text-slate-200',
        outline: 'border-white/15 bg-white/[0.03] text-slate-300',
        success: 'border-sky-400/30 bg-sky-500/15 text-sky-300',
        warning: 'border-amber-400/30 bg-amber-500/15 text-amber-300',
        destructive: 'border-rose-400/30 bg-rose-500/15 text-rose-300',
      },
    },
    defaultVariants: {
      variant: 'default',
    },
  }
);

export interface BadgeProps
  extends HTMLAttributes<HTMLSpanElement>,
    VariantProps<typeof badgeVariants> {}

export function Badge({ className, variant, ...props }: BadgeProps) {
  return <span className={cn(badgeVariants({ variant }), className)} {...props} />;
}
