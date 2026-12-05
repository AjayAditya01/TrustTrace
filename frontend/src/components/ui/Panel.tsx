import type { ReactNode } from 'react';
import { cn } from '@/lib/formatters';

interface PanelProps {
  children: ReactNode;
  className?: string;
  padding?: 'none' | 'sm' | 'md' | 'lg';
}

export function Panel({ children, className, padding = 'md' }: PanelProps) {
  const paddings = {
    none: '',
    sm: 'p-4',
    md: 'p-6',
    lg: 'p-8',
  };

  return (
    <div
      className={cn(
        'bg-[#FFFFFF] border border-[#E6E6E0] rounded-[12px]',
        paddings[padding],
        className
      )}
    >
      {children}
    </div>
  );
}
