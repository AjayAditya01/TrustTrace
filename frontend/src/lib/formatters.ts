import type { IdentityEventType, IncidentSeverity, IncidentStatus, RiskLevel } from '@/types/api';

export function formatDateTime(iso?: string | null): string {
  if (!iso) return '—';
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) return '—';
  return new Intl.DateTimeFormat('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(parsed);
}

export function formatShortDate(iso?: string | null): string {
  if (!iso) return '—';
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) return '—';
  return new Intl.DateTimeFormat('en-US', {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(parsed);
}

export function formatScore(score?: number | null, decimals = 3): string {
  if (score === null || score === undefined || Number.isNaN(score)) return '—';
  return score.toFixed(decimals);
}

export function formatThreshold(threshold?: number | null): string {
  if (threshold === null || threshold === undefined || Number.isNaN(threshold)) return '—';
  return Math.abs(threshold * 100 - Math.round(threshold * 100)) < 1e-6
    ? threshold.toFixed(2)
    : threshold.toFixed(3);
}

export function formatEventType(type: IdentityEventType | string): string {
  switch (type) {
    case 'login':
      return 'Sign-in';
    case 'password_reset':
      return 'Password reset';
    case 'recovery_change':
      return 'Recovery update';
    case 'profile_change':
      return 'Profile update';
    default:
      return type.replace(/_/g, ' ');
  }
}

export function formatRiskLabel(level?: RiskLevel | IncidentSeverity | null): string {
  if (!level) return 'Unknown';
  switch (level) {
    case 'LOW':
      return 'Low risk';
    case 'MEDIUM':
      return 'Medium risk';
    case 'HIGH':
      return 'High risk';
    case 'CRITICAL':
      return 'Critical';
    default:
      return level;
  }
}

export function formatIncidentStatus(status: IncidentStatus): string {
  switch (status) {
    case 'OPEN':
      return 'Open';
    case 'INVESTIGATING':
      return 'Investigating';
    case 'ESCALATED':
      return 'Escalated';
    case 'RESOLVED':
      return 'Resolved';
    case 'FALSE_POSITIVE':
      return 'False positive';
    default:
      return status;
  }
}

export function cn(...classes: Array<string | false | null | undefined>): string {
  return classes.filter(Boolean).join(' ');
}
