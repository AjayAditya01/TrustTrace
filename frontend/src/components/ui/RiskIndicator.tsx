import type { IncidentSeverity, IncidentStatus, RiskLevel } from '@/types/api';
import { formatIncidentStatus, formatRiskLabel } from '@/lib/formatters';

interface RiskIndicatorProps {
  level?: RiskLevel | IncidentSeverity | null;
  subtle?: boolean;
}

export function RiskIndicator({ level, subtle = false }: RiskIndicatorProps) {
  if (!level) {
    return (
      <span className="inline-flex items-center gap-2 text-[13px] text-[#777A73]">
        <span className="h-1.5 w-1.5 rounded-full bg-[#9A9D96]" />
        <span>Unscored</span>
      </span>
    );
  }

  const palette = {
    LOW: {
      dot: '#315B48',
      text: '#2A523F',
      bg: '#EEF3F0',
    },
    MEDIUM: {
      dot: '#A58A60',
      text: '#7A6139',
      bg: '#F6F1E7',
    },
    HIGH: {
      dot: '#9E473E',
      text: '#8B3A32',
      bg: '#F6ECEA',
    },
    CRITICAL: {
      dot: '#823028',
      text: '#742921',
      bg: '#F3E5E3',
    },
  }[level];

  if (subtle) {
    return (
      <span className="inline-flex items-center gap-2 text-[13px] font-medium" style={{ color: palette.text }}>
        <span className="h-1.5 w-1.5 rounded-full shrink-0" style={{ backgroundColor: palette.dot }} />
        <span>{formatRiskLabel(level)}</span>
      </span>
    );
  }

  return (
    <span
      className="inline-flex items-center gap-1.5 rounded-md px-2 py-0.5 text-[12px] font-medium"
      style={{ backgroundColor: palette.bg, color: palette.text }}
    >
      <span className="h-1.5 w-1.5 rounded-full shrink-0" style={{ backgroundColor: palette.dot }} />
      <span>{formatRiskLabel(level)}</span>
    </span>
  );
}

export function IncidentStatusPill({ status }: { status: IncidentStatus }) {
  const styles: Record<IncidentStatus, { dot: string; text: string; bg: string }> = {
    OPEN: { dot: '#9E473E', text: '#8B3A32', bg: '#F6ECEA' },
    INVESTIGATING: { dot: '#A58A60', text: '#7A6139', bg: '#F6F1E7' },
    ESCALATED: { dot: '#823028', text: '#742921', bg: '#F3E5E3' },
    RESOLVED: { dot: '#315B48', text: '#2A523F', bg: '#EEF3F0' },
    FALSE_POSITIVE: { dot: '#777A73', text: '#5D6059', bg: '#F0F0EC' },
  };

  const s = styles[status] ?? styles.OPEN;

  return (
    <span
      className="inline-flex items-center gap-1.5 rounded-md px-2 py-0.5 text-[12px] font-medium"
      style={{ backgroundColor: s.bg, color: s.text }}
    >
      <span className="h-1.5 w-1.5 rounded-full shrink-0" style={{ backgroundColor: s.dot }} />
      <span>{formatIncidentStatus(status)}</span>
    </span>
  );
}

export function SimulatedBadge({ className = '' }: { className?: string }) {
  return (
    <span
      className={`inline-flex items-center rounded px-1.5 py-0.5 text-[10.5px] font-mono font-medium uppercase tracking-[0.04em] bg-[#F0F0EC] border border-[#E6E6E0] text-[#5B5E57] ${className}`}
    >
      SIMULATED
    </span>
  );
}
