import { useCallback, useEffect, useState } from 'react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { Activity, RefreshCw } from 'lucide-react';
import { Panel } from '@/components/ui/Panel';
import { Button } from '@/components/ui/Button';
import { EmptyState } from '@/components/ui/EmptyState';
import { ApiUnavailableBanner } from '@/components/ui/ApiUnavailableBanner';
import { Skeleton } from '@/components/ui/Skeleton';
import { RiskIndicator } from '@/components/ui/RiskIndicator';
import { trustTraceApi } from '@/services/trustTraceApi';
import type { ActivityAnalytics } from '@/types/api';
import { formatEventType, formatScore, formatShortDate } from '@/lib/formatters';

export function ActivityPage() {
  const [range, setRange] = useState<'24h' | '7d' | '30d'>('7d');
  const [analytics, setAnalytics] = useState<ActivityAnalytics | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadAnalytics = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await trustTraceApi.getActivityAnalytics(range);
      setAnalytics(data);
    } catch (err) {
      setAnalytics(null);
      setError(err instanceof Error ? err.message : 'Unable to load activity analytics');
    } finally {
      setLoading(false);
    }
  }, [range]);

  useEffect(() => {
    void loadAnalytics();
  }, [loadAnalytics]);

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <p className="text-[12.5px] text-[#777A73]">Behavioural telemetry analytics</p>
          <h2 className="text-[22px] font-medium tracking-[-0.02em] text-[#20221F] mt-0.5">
            Activity Monitoring
          </h2>
        </div>

        <div className="flex items-center gap-2">
          <div className="inline-flex rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] p-0.5">
            {(['24h', '7d', '30d'] as const).map((r) => (
              <button
                key={r}
                type="button"
                onClick={() => setRange(r)}
                className={`px-3 py-1.5 text-[12.5px] font-medium rounded-[6px] transition-colors cursor-pointer ${
                  range === r
                    ? 'bg-[#20231F] text-[#F7F7F4]'
                    : 'text-[#777A73] hover:text-[#20221F]'
                }`}
              >
                {r}
              </button>
            ))}
          </div>
          <Button variant="secondary" size="sm" onClick={() => void loadAnalytics()} disabled={loading}>
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} strokeWidth={1.5} />
          </Button>
        </div>
      </div>

      {error && !loading && (
        <ApiUnavailableBanner
          endpoint={`/api/activity/analytics?range=${range}`}
          message={error}
          onRetry={() => void loadAnalytics()}
        />
      )}

      {/* Login & Failed Login Activity */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <Panel className="lg:col-span-8" padding="md">
          <div className="flex flex-wrap items-center justify-between gap-3 mb-5">
            <div>
              <h3 className="text-[15px] font-medium text-[#20221F]">
                Login &amp; failed login attempts
              </h3>
              <p className="text-[12.5px] text-[#777A73] mt-0.5">
                Authentication volume across the selected window
              </p>
            </div>
            <div className="flex items-center gap-4 text-[12px] text-[#777A73]">
              <span className="inline-flex items-center gap-1.5">
                <span className="h-2 w-2 rounded-full bg-[#315B48]" />
                Successful logins
              </span>
              <span className="inline-flex items-center gap-1.5">
                <span className="h-2 w-2 rounded-full bg-[#A58A60]" />
                Failed attempts
              </span>
            </div>
          </div>

          {loading ? (
            <Skeleton className="h-[250px] w-full" />
          ) : analytics && analytics.loginActivity.length > 0 ? (
            <div className="h-[250px] w-full">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={analytics.loginActivity} margin={{ top: 6, right: 12, left: -16, bottom: 0 }}>
                  <CartesianGrid stroke="#E6E6E0" strokeDasharray="3 3" vertical={false} />
                  <XAxis dataKey="period" tick={{ fill: '#777A73', fontSize: 11 }} axisLine={{ stroke: '#E6E6E0' }} tickLine={false} />
                  <YAxis tick={{ fill: '#777A73', fontSize: 11 }} axisLine={false} tickLine={false} allowDecimals={false} />
                  <Tooltip
                    contentStyle={{
                      backgroundColor: '#FFFFFF',
                      border: '1px solid #E6E6E0',
                      borderRadius: '8px',
                      fontSize: '12px',
                    }}
                  />
                  <Line type="monotone" dataKey="successfulLogins" name="Successful" stroke="#315B48" strokeWidth={2} dot={false} />
                  <Line type="monotone" dataKey="failedLogins" name="Failed" stroke="#A58A60" strokeWidth={1.8} dot={false} />
                </LineChart>
              </ResponsiveContainer>
            </div>
          ) : (
            <EmptyState
              icon={Activity}
              title="No authentication series"
              description="Login and failed-attempt trends populate from Java backend telemetry."
            />
          )}
        </Panel>

        {/* Event Distribution */}
        <Panel className="lg:col-span-4" padding="md">
          <h3 className="text-[15px] font-medium text-[#20221F]">Event distribution</h3>
          <p className="text-[12.5px] text-[#777A73] mt-0.5 mb-5">
            Breakdown by identity action category
          </p>

          {loading ? (
            <Skeleton className="h-[250px] w-full" />
          ) : analytics && analytics.eventDistribution.length > 0 ? (
            <div className="h-[250px] w-full">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart
                  data={analytics.eventDistribution.map((d) => ({
                    ...d,
                    label: formatEventType(d.eventType),
                  }))}
                  margin={{ top: 6, right: 8, left: -18, bottom: 0 }}
                >
                  <CartesianGrid stroke="#E6E6E0" strokeDasharray="3 3" vertical={false} />
                  <XAxis dataKey="label" tick={{ fill: '#777A73', fontSize: 11 }} axisLine={{ stroke: '#E6E6E0' }} tickLine={false} />
                  <YAxis tick={{ fill: '#777A73', fontSize: 11 }} axisLine={false} tickLine={false} allowDecimals={false} />
                  <Tooltip
                    contentStyle={{
                      backgroundColor: '#FFFFFF',
                      border: '1px solid #E6E6E0',
                      borderRadius: '8px',
                      fontSize: '12px',
                    }}
                  />
                  <Bar dataKey="count" name="Events" fill="#315B48" radius={[4, 4, 0, 0]} maxBarSize={36} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          ) : (
            <EmptyState
              icon={Activity}
              title="No event distribution"
              description="Category counts appear once events are available."
            />
          )}
        </Panel>
      </div>

      {/* Device Activity & Historical Timeline */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <Panel className="lg:col-span-5 overflow-hidden" padding="none">
          <div className="px-6 py-4 border-b border-[#E6E6E0]">
            <h3 className="text-[15px] font-medium text-[#20221F]">Device activity</h3>
            <p className="text-[12.5px] text-[#777A73]">Observed endpoints &amp; trust posture</p>
          </div>
          {loading ? (
            <div className="p-6"><Skeleton className="h-36 w-full" /></div>
          ) : analytics && analytics.deviceActivity.length > 0 ? (
            <div className="divide-y divide-[#E6E6E0]">
              {analytics.deviceActivity.map((dev) => (
                <div key={dev.deviceName} className="px-6 py-3.5 flex items-center justify-between gap-4">
                  <div>
                    <p className="text-[13.5px] font-medium text-[#20221F]">{dev.deviceName}</p>
                    <p className="text-[12px] text-[#777A73]">
                      {dev.platform} · Trust {formatScore(dev.trustScore, 2)}
                    </p>
                  </div>
                  <div className="text-right font-mono text-[12.5px]">
                    <p className="text-[#20221F]">{dev.eventCount} events</p>
                    <p className="text-[#856A40]">{dev.suspiciousCount} flagged</p>
                  </div>
                </div>
              ))}
            </div>
          ) : (
            <EmptyState
              icon={Activity}
              title="No device activity"
              description="Device-level breakdown will render when endpoint telemetry is present."
            />
          )}
        </Panel>

        <Panel className="lg:col-span-7 overflow-hidden" padding="none">
          <div className="px-6 py-4 border-b border-[#E6E6E0]">
            <h3 className="text-[15px] font-medium text-[#20221F]">Historical event timeline</h3>
            <p className="text-[12.5px] text-[#777A73]">Chronological sequence across monitored identities</p>
          </div>
          {loading ? (
            <div className="p-6"><Skeleton className="h-36 w-full" /></div>
          ) : analytics && analytics.timeline.length > 0 ? (
            <div className="divide-y divide-[#E6E6E0] max-h-[340px] overflow-y-auto">
              {analytics.timeline.map((evt) => (
                <div key={evt.eventId} className="px-6 py-3.5 flex items-center justify-between gap-4">
                  <div className="min-w-0">
                    <p className="text-[13.5px] font-medium text-[#20221F] truncate">
                      {formatEventType(evt.eventType)} ·{' '}
                      <span className="font-mono text-[12.5px] text-[#5B5E57]">{evt.accountId}</span>
                    </p>
                    <p className="text-[12px] font-mono text-[#777A73] mt-0.5">
                      {formatShortDate(evt.timestamp)} · {evt.location || 'Location unavailable'}
                    </p>
                  </div>
                  <RiskIndicator level={evt.riskStatus} subtle />
                </div>
              ))}
            </div>
          ) : (
            <EmptyState
              icon={Activity}
              title="Empty timeline"
              description="No historical events found in the selected time window."
            />
          )}
        </Panel>
      </div>
    </div>
  );
}
