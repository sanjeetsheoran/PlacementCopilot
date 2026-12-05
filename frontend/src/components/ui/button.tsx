import { forwardRef, type ButtonHTMLAttributes } from 'react';
import { Slot } from '@radix-ui/react-slot';
import { cva, type VariantProps } from 'class-variance-authority';
import { cn } from '@/lib/utils';

const styles = cva(
  'inline-flex items-center justify-center gap-2 rounded-xl text-sm font-medium transition-all duration-200 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#6366F1] disabled:pointer-events-none disabled:opacity-50',
  {
    variants: {
      variant: {
        default:
          'bg-[#6366F1] text-white shadow-md shadow-indigo-500/20 hover:bg-[#818CF8]',
        destructive: 'bg-rose-600 text-white shadow-sm hover:bg-rose-500',
        outline:
          'border border-white/15 bg-white/[0.04] text-[#F8FAFC] backdrop-blur-sm hover:border-indigo-400/40 hover:bg-white/[0.08]',
        secondary:
          'bg-white/10 text-[#F8FAFC] hover:bg-white/15',
        ghost: 'text-[#94A3B8] hover:bg-white/10 hover:text-[#F8FAFC]',
        link: 'text-indigo-400 underline-offset-4 hover:text-indigo-300 hover:underline',
      },
      size: {
        default: 'h-10 px-4 py-2',
        sm: 'h-8 px-3 text-xs',
        lg: 'h-11 px-6',
        icon: 'h-9 w-9',
      },
    },
    defaultVariants: {
      variant: 'default',
      size: 'default',
    },
  }
);

export interface ButtonProps
  extends ButtonHTMLAttributes<HTMLButtonElement>,
    VariantProps<typeof styles> {
  asChild?: boolean;
}

export const Button = forwardRef<HTMLButtonElement, ButtonProps>(
  ({ className, variant, size, asChild = false, ...props }, ref) => {
    const Element = asChild ? Slot : 'button';
    return <Element ref={ref} className={cn(styles({ variant, size }), className)} {...props} />;
  }
);
Button.displayName = 'Button';
