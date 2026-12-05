import { cn } from '@/lib/formatters';

export function Skeleton({ className }: { className?: string }) {
  return (
    <div
      className={cn(
        'rounded-[6px] bg-[#ECECE6] animate-pulse',
        className
      )}
      aria-hidden="true"
    />
  );
}

export function TableSkeleton({ rows = 5, cols = 5 }: { rows?: number; cols?: number }) {
  return (
    <div className="divide-y divide-[#E6E6E0]">
      {Array.from({ length: rows }).map((_, rowIndex) => (
        <div key={rowIndex} className="flex items-center gap-4 px-5 py-3.5">
          {Array.from({ length: cols }).map((__, colIndex) => (
            <Skeleton
              key={colIndex}
              className={cn(
                'h-4',
                colIndex === 0 ? 'w-32' : colIndex === cols - 1 ? 'w-20 ml-auto' : 'w-24'
              )}
            />
          ))}
        </div>
      ))}
    </div>
  );
}
