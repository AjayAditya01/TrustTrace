import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { ArrowRight, Bell, RefreshCw, ShieldCheck } from 'lucide-react';
import { Panel } from '@/components/ui/Panel';
import { Button } from '@/components/ui/Button';
import { AnimatedCounter } from '@/components/ui/AnimatedCounter';
import { RiskIndicator, SimulatedBadge } from '@/components/ui/RiskIndicator';
import { EmptyState } from '@/components/ui/EmptyState';
import { ApiUnavailableBanner } from '@/components/ui/ApiUnavailableBanner';
import { Skeleton, TableSkeleton } from '@/components/ui/Skeleton';
import { trustTraceApi } from '@/services/trustTraceApi';
import { ApiError } from '@/services/apiClient';
import { useAuth } from '@/context/AuthContext';
import type { DashboardSummary } from '@/types/api';
import {
  formatDateTime,
  formatEventType,
  formatRiskLabel,
  formatScore,
  formatShortDate,
} from '@/lib/formatters';

export function OverviewPage() {
  const { user } = useAuth();
  const [summary, setSummary] = useState<DashboardSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<ApiError | Error | null>(null);

  const fetchSummary = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await trustTraceApi.getDashboardSummary();
      setSummary(data);
    } catch (err) {
      setSummary(null);
      setError(err instanceof Error ? err : new Error('Failed to load overview'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void fetchSummary();
  }, [fetchSummary]);

  return (
    <div className="space-y-6">
      {/* Calm Header */}
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pb-5 border-b border-[#E6E6E0]">
        <div>
          <p className="text-[12.5px] text-[#777A73]">
            {user?.fullName ? `Workspace · ${user.fullName}` : 'Security posture overview'}
          </p>
          <h2 className="text-[22px] font-medium tracking-[-0.02em] text-[#20221F] mt-0.5">
            {summary?.accountSecuritySummary || 'Identity behaviour and event telemetry'}
          </h2>
        </div>

        <div className="flex items-center gap-3">
          <span className="text-[12px] font-mono text-[#777A73]">
            Last updated: {summary ? formatDateTime(summary.lastUpdatedAt) : 'Not synced'}
          </span>
          <Button
            variant="secondary"
            size="sm"
            onClick={() => void fetchSummary()}
            disabled={loading}
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} strokeWidth={1.5} />
            Refresh
          </Button>
        </div>
      </div>

      {error && !loading && (
        <ApiUnavailableBanner
          endpoint="/api/dashboard/summary"
          message={error.message}
          onRetry={() => void fetchSummary()}
        />
      )}

      {/* Key Statistics Strip with subtle hairline dividers */}
      <Panel padding="none" className="overflow-hidden">
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 divide-y sm:divide-y-0 sm:divide-x divide-[#E6E6E0]">
          <div className="p-6">
            <p className="text-[12.5px] text-[#777A73]">Total security events</p>
            {loading ? (
              <Skeleton className="h-8 w-20 mt-2.5" />
            ) : (
              <p className="text-[28px] font-medium tracking-[-0.02em] text-[#20221F] mt-2">
                <AnimatedCounter value={summary?.totalSecurityEvents ?? null} />
              </p>
            )}
            <p className="text-[12px] text-[#777A73] mt-1">Observed via Java gateway</p>
          </div>

          <div className="p-6">
            <p className="text-[12.5px] text-[#777A73]">Suspicious events</p>
            {loading ? (
              <Skeleton className="h-8 w-20 mt-2.5" />
            ) : (
              <p className="text-[28px] font-medium tracking-[-0.02em] text-[#20221F] mt-2">
                <AnimatedCounter value={summary?.suspiciousEvents ?? null} />
              </p>
            )}
            <p className="text-[12px] text-[#777A73] mt-1">Flagged above risk gate</p>
          </div>

          <div className="p-6">
            <p className="text-[12.5px] text-[#777A73]">Active alerts</p>
            {loading ? (
              <Skeleton className="h-8 w-20 mt-2.5" />
            ) : (
              <p className="text-[28px] font-medium tracking-[-0.02em] text-[#20221F] mt-2">
                <AnimatedCounter value={summary?.activeAlerts ?? null} />
              </p>
            )}
            <p className="text-[12px] text-[#777A73] mt-1">Pending analyst review</p>
          </div>

          <div className="p-6">
            <p className="text-[12.5px] text-[#777A73]">Account risk status</p>
            {loading ? (
              <Skeleton className="h-8 w-28 mt-2.5" />
            ) : summary ? (
              <div className="mt-3">
                <RiskIndicator level={summary.accountRiskStatus} />
              </div>
            ) : (
              <p className="text-[28px] font-medium text-[#20221F] mt-2 tabular-nums">—</p>
            )}
            <p className="text-[12px] text-[#777A73] mt-2">
              {summary?.averageAccountRiskScore !== undefined && summary?.averageAccountRiskScore !== null
                ? `Mean score ${formatScore(summary.averageAccountRiskScore)}`
                : 'Awaiting assessment data'}
            </p>
          </div>
        </div>
      </Panel>

      {/* Main Grid: Security Activity Chart + Risk Summary */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <Panel className="lg:col-span-8" padding="md">
          <div className="flex flex-wrap items-center justify-between gap-3 mb-5">
            <div>
              <h3 className="text-[15px] font-medium text-[#20221F]">Security activity</h3>
              <p className="text-[12.5px] text-[#777A73] mt-0.5">
                Total vs. suspicious identity events reported by the Java backend
              </p>
            </div>
            <div className="flex items-center gap-4 text-[12px] text-[#777A73]">
              <span className="inline-flex items-center gap-1.5">
                <span className="h-2 w-2 rounded-full bg-[#315B48]" />
                Total events
              </span>
              <span className="inline-flex items-center gap-1.5">
                <span className="h-2 w-2 rounded-full bg-[#A58A60]" />
                Suspicious
              </span>
            </div>
          </div>

          {loading ? (
            <Skeleton className="h-[240px] w-full" />
          ) : summary && summary.activitySeries.length > 0 ? (
            <div className="h-[240px] w-full">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={summary.activitySeries} margin={{ top: 6, right: 12, left: -16, bottom: 0 }}>
                  <CartesianGrid stroke="#E6E6E0" strokeDasharray="3 3" vertical={false} />
                  <XAxis
                    dataKey="label"
                    tick={{ fill: '#777A73', fontSize: 11 }}
                    axisLine={{ stroke: '#E6E6E0' }}
                    tickLine={false}
                  />
                  <YAxis
                    tick={{ fill: '#777A73', fontSize: 11 }}
                    axisLine={false}
                    tickLine={false}
                    allowDecimals={false}
                  />
                  <Tooltip
                    contentStyle={{
                      backgroundColor: '#FFFFFF',
                      border: '1px solid #E6E6E0',
                      borderRadius: '8px',
                      fontSize: '12px',
                      color: '#20221F',
                    }}
                  />
                  <Line
                    type="monotone"
                    dataKey="totalEvents"
                    name="Total events"
                    stroke="#315B48"
                    strokeWidth={2}
                    dot={false}
                    activeDot={{ r: 4, fill: '#315B48' }}
                  />
                  <Line
                    type="monotone"
                    dataKey="suspiciousEvents"
                    name="Suspicious"
                    stroke="#A58A60"
                    strokeWidth={1.8}
                    dot={false}
                    activeDot={{ r: 4, fill: '#A58A60' }}
                  />
                </LineChart>
              </ResponsiveContainer>
            </div>
          ) : (
            <EmptyState
              icon={ShieldCheck}
              title="No activity series available"
              description="Once the Java backend records identity events, hourly or daily volume trends will render here."
            />
          )}
        </Panel>

        {/* Risk Assessment Summary */}
        <Panel className="lg:col-span-4 flex flex-col justify-between" padding="md">
          <div>
            <h3 className="text-[15px] font-medium text-[#20221F]">Risk assessment summary</h3>
            <p className="text-[12.5px] text-[#777A73] mt-0.5">
              Current posture from Temporal Random Forest evaluation
            </p>

            <div className="mt-6 space-y-4">
              <div className="flex items-center justify-between py-2.5 border-b border-[#E6E6E0]">
                <span className="text-[13px] text-[#777A73]">Account posture</span>
                <span className="text-[13px] font-medium text-[#20221F]">
                  {summary ? formatRiskLabel(summary.accountRiskStatus) : '—'}
                </span>
              </div>
              <div className="flex items-center justify-between py-2.5 border-b border-[#E6E6E0]">
                <span className="text-[13px] text-[#777A73]">Mean risk score</span>
                <span className="text-[13px] font-mono text-[#20221F]">
                  {formatScore(summary?.averageAccountRiskScore)}
                </span>
              </div>
              <div className="flex items-center justify-between py-2.5 border-b border-[#E6E6E0]">
                <span className="text-[13px] text-[#777A73]">Suspicious ratio</span>
                <span className="text-[13px] font-mono text-[#20221F]">
                  {summary && summary.totalSecurityEvents > 0
                    ? `${((summary.suspiciousEvents / summary.totalSecurityEvents) * 100).toFixed(1)}%`
                    : '—'}
                </span>
              </div>
            </div>
          </div>

          <div className="mt-6 pt-4 border-t border-[#E6E6E0] flex items-center justify-between">
            <Link
              to="/app/threats"
              className="inline-flex items-center gap-1.5 text-[13px] font-medium text-[#315B48] hover:text-[#264839]"
            >
              Inspect ML assessments
              <ArrowRight className="h-3.5 w-3.5" strokeWidth={1.5} />
            </Link>
            <Link
              to="/app/simulation"
              className="text-[12.5px] text-[#777A73] hover:text-[#20221F]"
            >
              Run simulation
            </Link>
          </div>
        </Panel>
      </div>

      {/* Bottom Grid: Recent Events + Recent Alerts */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <Panel className="lg:col-span-7 overflow-hidden" padding="none">
          <div className="px-6 py-4 border-b border-[#E6E6E0] flex items-center justify-between">
            <div>
              <h3 className="text-[15px] font-medium text-[#20221F]">Recent events</h3>
              <p className="text-[12.5px] text-[#777A73]">Latest identity telemetry</p>
            </div>
            <Link
              to="/app/monitoring"
              className="text-[12.5px] font-medium text-[#315B48] hover:underline"
            >
              View all
            </Link>
          </div>

          {loading ? (
            <TableSkeleton rows={4} cols={4} />
          ) : summary && summary.recentEvents.length > 0 ? (
            <div className="divide-y divide-[#E6E6E0]">
              {summary.recentEvents.slice(0, 6).map((evt) => (
                <div
                  key={evt.eventId}
                  className="px-6 py-3.5 flex items-center justify-between gap-4 hover:bg-[#F7F7F4] transition-colors"
                >
                  <div className="min-w-0">
                    <p className="text-[13.5px] font-medium text-[#20221F] truncate">
                      {formatEventType(evt.eventType)} ·{' '}
                      <span className="font-mono text-[12.5px] text-[#5B5E57]">{evt.accountId}</span>
                    </p>
                    <p className="text-[12px] text-[#777A73] mt-0.5 truncate">
                      {evt.deviceName || 'Unknown device'} · {formatShortDate(evt.timestamp)}
                    </p>
                  </div>
                  <RiskIndicator level={evt.riskStatus} subtle />
                </div>
              ))}
            </div>
          ) : (
            <EmptyState
              icon={ShieldCheck}
              title="No recent identity events"
              description="Identity sign-ins and account changes ingested by the Java service will appear here."
            />
          )}
        </Panel>

        <Panel className="lg:col-span-5 overflow-hidden" padding="none">
          <div className="px-6 py-4 border-b border-[#E6E6E0] flex items-center justify-between">
            <div>
              <h3 className="text-[15px] font-medium text-[#20221F]">Recent alerts</h3>
              <p className="text-[12.5px] text-[#777A73]">Threshold crossings &amp; anomalies</p>
            </div>
            <Link
              to="/app/incidents"
              className="text-[12.5px] font-medium text-[#315B48] hover:underline"
            >
              Incident center
            </Link>
          </div>

          {loading ? (
            <TableSkeleton rows={4} cols={2} />
          ) : summary && summary.recentAlerts.length > 0 ? (
            <div className="divide-y divide-[#E6E6E0]">
              {summary.recentAlerts.slice(0, 5).map((alert) => (
                <div key={alert.alertId} className="px-6 py-3.5">
                  <div className="flex items-center justify-between gap-2 mb-1">
                    <div className="flex items-center gap-2">
                      <RiskIndicator level={alert.severity} subtle />
                      {alert.simulated && <SimulatedBadge />}
                    </div>
                    <span className="text-[11.5px] font-mono text-[#777A73]">
                      {formatShortDate(alert.createdAt)}
                    </span>
                  </div>
                  <p className="text-[13.5px] font-medium text-[#20221F]">{alert.title}</p>
                  <p className="text-[12.5px] text-[#777A73] mt-0.5 line-clamp-2">
                    {alert.description}
                  </p>
                </div>
              ))}
            </div>
          ) : (
            <EmptyState
              icon={Bell}
              title="No active alerts"
              description="Alerts are created automatically when an account crosses the configured ML risk threshold."
            />
          )}
        </Panel>
      </div>
    </div>
  );
}
