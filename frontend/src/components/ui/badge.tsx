import type { HTMLAttributes } from 'react';
import { cva, type VariantProps } from 'class-variance-authority';
import { cn } from '@/lib/utils';

const badgeVariants = cva(
  'inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium transition-colors',
  {
    variants: {
      variant: {
        default: 'border-transparent bg-[#7f2238]/10 text-[#7f2238] dark:bg-rose-500/20 dark:text-rose-200',
        secondary: 'border-transparent bg-black/5 text-[#3d2c26] dark:bg-white/10 dark:text-white/85',
        outline: 'border-black/10 bg-white/50 text-foreground dark:border-white/15 dark:bg-white/5',
        success: 'border-emerald-500/25 bg-emerald-500/15 text-emerald-700 dark:text-emerald-300',
        warning: 'border-amber-500/25 bg-amber-500/15 text-amber-800 dark:text-amber-300',
        destructive: 'border-rose-500/25 bg-rose-500/15 text-rose-700 dark:text-rose-300',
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
