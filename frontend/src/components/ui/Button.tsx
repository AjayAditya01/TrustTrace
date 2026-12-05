import type { ButtonHTMLAttributes, ReactNode } from 'react';
import { cn } from '@/lib/formatters';

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: 'primary' | 'secondary' | 'ghost' | 'danger';
  size?: 'sm' | 'md' | 'lg';
  children: ReactNode;
}

export function Button({
  variant = 'primary',
  size = 'md',
  className,
  children,
  ...props
}: ButtonProps) {
  const variants = {
    primary:
      'bg-[#20231F] text-[#F7F7F4] hover:bg-[#2F332D] active:scale-[0.99] border border-transparent',
    secondary:
      'bg-[#FFFFFF] text-[#20221F] border border-[#E6E6E0] hover:bg-[#F0F0EC] hover:border-[#D5D5CD] active:scale-[0.99]',
    ghost:
      'bg-transparent text-[#5B5E57] hover:text-[#20221F] hover:bg-[#F0F0EC] border border-transparent',
    danger:
      'bg-[#9E473E] text-[#FFFFFF] hover:bg-[#883B33] active:scale-[0.99] border border-transparent',
  };

  const sizes = {
    sm: 'h-8 px-3 text-[13px] rounded-[8px]',
    md: 'h-9 px-4 text-[13.5px] rounded-[8px]',
    lg: 'h-11 px-5 text-[14px] rounded-[8px]',
  };

  return (
    <button
      className={cn(
        'inline-flex items-center justify-center gap-2 font-medium transition-[background-color,border-color,color,transform] duration-200 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#315B48]/40 disabled:opacity-45 disabled:pointer-events-none cursor-pointer',
        variants[variant],
        sizes[size],
        className
      )}
      {...props}
    >
      {children}
    </button>
  );
}
