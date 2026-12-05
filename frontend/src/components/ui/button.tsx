import { forwardRef, type ButtonHTMLAttributes } from 'react';
import { Slot } from '@radix-ui/react-slot';
import { cva, type VariantProps } from 'class-variance-authority';
import { cn } from '@/lib/utils';

const styles = cva(
  'inline-flex items-center justify-center gap-2 rounded-xl text-sm font-medium transition-all duration-200 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:pointer-events-none disabled:opacity-50',
  {
    variants: {
      variant: {
        default:
          'bg-[#2b201d] text-white shadow-sm hover:bg-[#3d2e2a] dark:bg-[#802339] dark:hover:bg-[#962943]',
        destructive: 'bg-destructive text-destructive-foreground shadow-sm hover:bg-destructive/90',
        outline:
          'border border-black/10 bg-white/70 text-foreground backdrop-blur-sm hover:bg-white dark:border-white/15 dark:bg-white/5 dark:hover:bg-white/10',
        secondary:
          'bg-[#e9dfd6] text-[#2b201d] hover:bg-[#dfd2c6] dark:bg-white/10 dark:text-white dark:hover:bg-white/15',
        ghost: 'hover:bg-black/5 hover:text-foreground dark:hover:bg-white/10',
        link: 'text-[#7f2238] underline-offset-4 hover:underline dark:text-rose-300',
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
