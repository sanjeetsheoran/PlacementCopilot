import type { HTMLAttributes } from 'react';
import { cva, type VariantProps } from 'class-variance-authority';
import { cn } from '@/lib/utils';

const alertVariants = cva('rounded-2xl border px-4 py-3 text-sm backdrop-blur-md', {
  variants: {
    variant: {
      default: 'border-white/10 bg-[#0F1422]/85 text-[#F8FAFC]',
      destructive: 'border-rose-400/35 bg-rose-500/15 text-rose-200',
      success: 'border-sky-400/35 bg-sky-500/15 text-sky-100',
      warning: 'border-amber-400/35 bg-amber-500/15 text-amber-100',
    },
  },
  defaultVariants: {
    variant: 'default',
  },
});

export interface AlertProps extends HTMLAttributes<HTMLDivElement>, VariantProps<typeof alertVariants> {}

export function Alert({ className, variant, ...props }: AlertProps) {
  return <div role="alert" className={cn(alertVariants({ variant }), className)} {...props} />;
}
