import type { LucideIcon } from 'lucide-react';
import type { ReactNode } from 'react';

interface EmptyStateProps {
  icon: LucideIcon;
  title: string;
  description: string;
  action?: ReactNode;
}

export function EmptyState({ icon: Icon, title, description, action }: EmptyStateProps) {
  return (
    <div className="flex flex-col items-center justify-center text-center py-12 px-6">
      <div className="h-10 w-10 rounded-[10px] bg-[#F0F0EC] border border-[#E6E6E0] flex items-center justify-center text-[#777A73] mb-3.5">
        <Icon className="h-4.5 w-4.5" strokeWidth={1.5} />
      </div>
      <h3 className="text-[14px] font-medium text-[#20221F] mb-1">{title}</h3>
      <p className="text-[13px] text-[#777A73] max-w-sm leading-relaxed">{description}</p>
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}
