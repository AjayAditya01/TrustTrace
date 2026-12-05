import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useOutletContext } from 'react-router-dom';
import { ChevronLeft, ChevronRight, Eye, Plus, RefreshCw, Search } from 'lucide-react';
import type { AppShellOutletContext } from '@/components/layout/AppShell';
import { Panel } from '@/components/ui/Panel';
import { Button } from '@/components/ui/Button';
import { DataTable, type ColumnDef } from '@/components/ui/DataTable';
import { RiskIndicator } from '@/components/ui/RiskIndicator';
import { SlideOver } from '@/components/ui/SlideOver';
import { Modal } from '@/components/ui/Modal';
import { EmptyState } from '@/components/ui/EmptyState';
import { ApiUnavailableBanner } from '@/components/ui/ApiUnavailableBanner';
import { TableSkeleton } from '@/components/ui/Skeleton';
import { useToast } from '@/components/ui/ToastProvider';
import { trustTraceApi } from '@/services/trustTraceApi';
import type {
  IdentityEventRecord,
  IdentityEventType,
  IngestEventPayload,
  PaginatedResponse,
} from '@/types/api';
import { formatDateTime, formatEventType, formatScore } from '@/lib/formatters';

export function IdentityMonitoringPage() {
  const { globalSearch } = useOutletContext<AppShellOutletContext>();
  const { pushToast } = useToast();

  const [search, setSearch] = useState('');
  const [eventType, setEventType] = useState('ALL');
  const [riskStatus, setRiskStatus] = useState('ALL');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [includeSimulated, setIncludeSimulated] = useState(false);
  const [sortBy, setSortBy] = useState('timestamp');
  const [sortDir, setSortDir] = useState<'asc' | 'desc'>('desc');
  const [page, setPage] = useState(1);
  const pageSize = 15;

  const [data, setData] = useState<PaginatedResponse<IdentityEventRecord> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selectedEvent, setSelectedEvent] = useState<IdentityEventRecord | null>(null);
  const [retrying, setRetrying] = useState(false);

  const [ingestOpen, setIngestOpen] = useState(false);
  const [ingesting, setIngesting] = useState(false);
  const [ingestForm, setIngestForm] = useState<IngestEventPayload>({
    eventType: 'login',
    loginSuccessful: true,
    deviceId: 'DEV-WORKSTATION-01',
    deviceName: 'MacBook Pro · Chrome',
    operatingSystem: 'macOS',
    browser: 'Chrome',
    location: 'Mumbai, IN',
    country: 'IN',
    ipAddress: '203.0.113.24',
    isNewDevice: false,
    isNewCountry: false,
    failedLoginAttempts: 0,
    ipRiskScore: 0.1,
    deviceTrustScore: 0.9,
    geoVelocityKmh: 5,
    mfaSuccess: true,
  });

  const effectiveSearch = search || globalSearch;

  const fetchEvents = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await trustTraceApi.getIdentityEvents({
        search: effectiveSearch.trim() || undefined,
        eventType,
        riskStatus,
        fromDate: fromDate || undefined,
        toDate: toDate || undefined,
        includeSimulated,
        sortBy,
        sortDir,
        page,
        pageSize,
      });
      setData(response);
    } catch (err) {
      setData(null);
      setError(err instanceof Error ? err.message : 'Unable to fetch identity events');
    } finally {
      setLoading(false);
    }
  }, [effectiveSearch, eventType, riskStatus, fromDate, toDate, includeSimulated, sortBy, sortDir, page]);

  useEffect(() => {
    void fetchEvents();
  }, [fetchEvents]);

  const handleIngestSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setIngesting(true);
    try {
      const result = await trustTraceApi.ingestEvent(ingestForm);
      pushToast({
        title: 'Identity event scored via Java → ML Engine',
        description: `${result.event.eventId} · Event score ${formatScore(result.assessment.eventModelScore)}`,
        tone: result.assessment.accountThresholdCrossed ? 'warning' : 'success',
      });
      setIngestOpen(false);
      await fetchEvents();
      setSelectedEvent(result.event);
    } catch (err) {
      pushToast({
        title: 'Event scoring notice',
        description: err instanceof Error ? err.message : 'Unable to score event',
        tone: 'error',
      });
      await fetchEvents();
    } finally {
      setIngesting(false);
    }
  };

  const handleRetryPrediction = async (eventId: string) => {
    setRetrying(true);
    try {
      const res = await trustTraceApi.retryEventPrediction(eventId);
      setSelectedEvent(res.event);
      pushToast({
        title: 'ML scoring completed',
        description: `Event ${eventId} scored (${formatScore(res.assessment.eventModelScore)}).`,
        tone: 'success',
      });
      await fetchEvents();
    } catch (err) {
      pushToast({
        title: 'Retry failed',
        description: err instanceof Error ? err.message : 'ML Engine still unavailable',
        tone: 'error',
      });
    } finally {
      setRetrying(false);
    }
  };

  const handleSort = (key: string) => {
    if (sortBy === key) {
      setSortDir((prev) => (prev === 'asc' ? 'desc' : 'asc'));
    } else {
      setSortBy(key);
      setSortDir('desc');
    }
    setPage(1);
  };

  const columns: ColumnDef<IdentityEventRecord>[] = [
    {
      key: 'eventType',
      header: 'Event type',
      sortable: true,
      render: (row) => (
        <div>
          <div className="flex items-center gap-2">
            <p className="font-medium text-[#20221F]">{formatEventType(row.eventType)}</p>
            {row.simulated && (
              <span className="text-[11px] font-mono px-1.5 py-0.5 rounded bg-[#F0F0EC] text-[#5B5E57]">
                Simulated
              </span>
            )}
            {row.predictionStatus === 'ML_UNAVAILABLE' && (
              <span className="text-[11px] font-mono px-1.5 py-0.5 rounded bg-[#F6F1E7] text-[#856A40]">
                Pending ML
              </span>
            )}
          </div>
          <p className="text-[11.5px] font-mono text-[#777A73]">{row.eventId}</p>
        </div>
      ),
    },
    {
      key: 'accountId',
      header: 'Account',
      sortable: true,
      render: (row) => (
        <div>
          <p className="font-mono text-[13px] text-[#20221F]">{row.accountId}</p>
          {row.accountLabel && (
            <p className="text-[12px] text-[#777A73]">{row.accountLabel}</p>
          )}
        </div>
      ),
    },
    {
      key: 'deviceName',
      header: 'Device',
      render: (row) => (
        <span className="text-[13px] text-[#5B5E57]">{row.deviceName || row.deviceId || '—'}</span>
      ),
    },
    {
      key: 'timestamp',
      header: 'Timestamp',
      sortable: true,
      render: (row) => (
        <span className="font-mono text-[12.5px] text-[#5B5E57]">
          {formatDateTime(row.timestamp)}
        </span>
      ),
    },
    {
      key: 'location',
      header: 'Location',
      render: (row) => (
        <span className="text-[13px] text-[#5B5E57]">{row.location || 'Unavailable'}</span>
      ),
    },
    {
      key: 'riskStatus',
      header: 'Risk status',
      sortable: true,
      align: 'right',
      render: (row) => <RiskIndicator level={row.riskStatus} subtle />,
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <p className="text-[12.5px] text-[#777A73]">Event investigation ledger</p>
          <h2 className="text-[22px] font-medium tracking-[-0.02em] text-[#20221F] mt-0.5">
            Identity Monitoring
          </h2>
        </div>
        <div className="flex items-center gap-2.5">
          <Button variant="primary" size="sm" onClick={() => setIngestOpen(true)}>
            <Plus className="h-3.5 w-3.5" strokeWidth={1.5} />
            Record event
          </Button>
          <Button variant="secondary" size="sm" onClick={() => void fetchEvents()} disabled={loading}>
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} strokeWidth={1.5} />
            Sync events
          </Button>
        </div>
      </div>

      {/* Filters Toolbar */}
      <Panel padding="sm">
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-6 gap-3">
          <div className="relative lg:col-span-2">
            <Search
              className="h-3.5 w-3.5 text-[#777A73] absolute left-3 top-1/2 -translate-y-1/2"
              strokeWidth={1.5}
            />
            <input
              type="search"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(1);
              }}
              placeholder="Search account, event ID, IP, location"
              className="w-full h-9 pl-8 pr-3 rounded-[8px] border border-[#E6E6E0] bg-[#F7F7F4] text-[13px] text-[#20221F] placeholder:text-[#9A9D96] focus:outline-none focus:bg-[#FFFFFF] focus:border-[#315B48]"
            />
          </div>

          <select
            aria-label="Filter by event type"
            value={eventType}
            onChange={(e) => {
              setEventType(e.target.value);
              setPage(1);
            }}
            className="h-9 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[13px] text-[#20221F] focus:outline-none focus:border-[#315B48]"
          >
            <option value="ALL">All event types</option>
            <option value="login">Sign-in</option>
            <option value="password_reset">Password reset</option>
            <option value="recovery_change">Recovery update</option>
            <option value="profile_change">Profile update</option>
          </select>

          <select
            aria-label="Filter by risk status"
            value={riskStatus}
            onChange={(e) => {
              setRiskStatus(e.target.value);
              setPage(1);
            }}
            className="h-9 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[13px] text-[#20221F] focus:outline-none focus:border-[#315B48]"
          >
            <option value="ALL">All risk levels</option>
            <option value="LOW">Low risk</option>
            <option value="MEDIUM">Medium risk</option>
            <option value="HIGH">High risk</option>
          </select>

          <input
            type="date"
            aria-label="From date"
            value={fromDate}
            onChange={(e) => {
              setFromDate(e.target.value);
              setPage(1);
            }}
            className="h-9 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[13px] text-[#20221F] focus:outline-none focus:border-[#315B48]"
          />

          <input
            type="date"
            aria-label="To date"
            value={toDate}
            onChange={(e) => {
              setToDate(e.target.value);
              setPage(1);
            }}
            className="h-9 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[13px] text-[#20221F] focus:outline-none focus:border-[#315B48]"
          />
        </div>
        <div className="mt-3 pt-2.5 border-t border-[#E6E6E0] flex items-center justify-between">
          <label className="inline-flex items-center gap-2 text-[12.5px] text-[#5B5E57] cursor-pointer">
            <input
              type="checkbox"
              checked={includeSimulated}
              onChange={(e) => {
                setIncludeSimulated(e.target.checked);
                setPage(1);
              }}
              className="h-3.5 w-3.5 accent-[#315B48]"
            />
            <span>Include simulated events from Simulation Lab</span>
          </label>
        </div>
      </Panel>

      {error && !loading && (
        <ApiUnavailableBanner
          endpoint="/api/identity/events"
          message={error}
          onRetry={() => void fetchEvents()}
        />
      )}

      <Panel padding="none" className="overflow-hidden">
        {loading ? (
          <TableSkeleton rows={7} cols={6} />
        ) : data && data.items.length > 0 ? (
          <>
            <DataTable
              columns={columns}
              data={data.items}
              rowKey={(row) => row.eventId}
              selectedKey={selectedEvent?.eventId ?? null}
              onRowClick={(row) => setSelectedEvent(row)}
              sortKey={sortBy}
              sortDirection={sortDir}
              onSort={handleSort}
            />

            <div className="px-5 py-3.5 border-t border-[#E6E6E0] flex flex-wrap items-center justify-between gap-3 bg-[#FAF9F6]">
              <p className="text-[12.5px] text-[#777A73] tabular-nums">
                Showing page {data.page} of {Math.max(1, data.totalPages)} · {data.total} events
              </p>
              <div className="flex items-center gap-2">
                <Button
                  variant="secondary"
                  size="sm"
                  disabled={page <= 1}
                  onClick={() => setPage((p) => Math.max(1, p - 1))}
                >
                  <ChevronLeft className="h-3.5 w-3.5" strokeWidth={1.5} />
                  Previous
                </Button>
                <Button
                  variant="secondary"
                  size="sm"
                  disabled={page >= data.totalPages}
                  onClick={() => setPage((p) => p + 1)}
                >
                  Next
                  <ChevronRight className="h-3.5 w-3.5" strokeWidth={1.5} />
                </Button>
              </div>
            </div>
          </>
        ) : (
          <EmptyState
            icon={Eye}
            title="No identity events found"
            description="No events match your current query or the Java backend has not recorded identity telemetry yet."
          />
        )}
      </Panel>

      {/* Event Investigation Side Panel */}
      <SlideOver
        open={selectedEvent !== null}
        onClose={() => setSelectedEvent(null)}
        title={selectedEvent ? formatEventType(selectedEvent.eventType) : 'Event details'}
        subtitle={selectedEvent ? `Event ${selectedEvent.eventId}` : undefined}
      >
        {selectedEvent && (
          <div className="space-y-6">
            <div className="flex items-center justify-between pb-4 border-b border-[#E6E6E0]">
              <div>
                <p className="text-[12px] text-[#777A73]">Risk assessment</p>
                <div className="mt-1">
                  <RiskIndicator level={selectedEvent.riskStatus} />
                </div>
              </div>
              <div className="text-right">
                <p className="text-[12px] text-[#777A73]">Event score</p>
                <p className="text-[18px] font-mono font-medium text-[#20221F] mt-0.5">
                  {formatScore(selectedEvent.eventModelScore)}
                </p>
              </div>
            </div>

            <dl className="divide-y divide-[#E6E6E0] text-[13.5px]">
              {[
                ['Account ID', selectedEvent.accountId],
                ['Timestamp', formatDateTime(selectedEvent.timestamp)],
                ['Device', selectedEvent.deviceName || selectedEvent.deviceId || '—'],
                ['Location', selectedEvent.location || 'Unavailable'],
                ['IP address', selectedEvent.ipAddress || '—'],
                ['New device flag', selectedEvent.isNewDevice === undefined ? '—' : selectedEvent.isNewDevice ? 'Yes' : 'No'],
                ['New country flag', selectedEvent.isNewCountry === undefined ? '—' : selectedEvent.isNewCountry ? 'Yes' : 'No'],
                ['MFA verification', selectedEvent.mfaSuccess === undefined ? '—' : selectedEvent.mfaSuccess ? 'Succeeded' : 'Failed / Bypassed'],
                ['Failed login attempts', selectedEvent.failedLoginAttempts ?? '—'],
                ['IP risk score', formatScore(selectedEvent.ipRiskScore)],
                ['Device trust score', formatScore(selectedEvent.deviceTrustScore)],
                ['Geo velocity (km/h)', selectedEvent.geoVelocityKmh ?? '—'],
              ].map(([label, val]) => (
                <div key={String(label)} className="py-2.5 flex items-center justify-between gap-4">
                  <dt className="text-[#777A73]">{label}</dt>
                  <dd className="font-mono text-[13px] text-[#20221F] text-right">{val}</dd>
                </div>
              ))}
            </dl>

            <div className="pt-4 border-t border-[#E6E6E0] flex flex-wrap items-center justify-between gap-2">
              {selectedEvent.predictionStatus === 'ML_UNAVAILABLE' ||
              selectedEvent.predictionStatus === 'FAILED' ? (
                <Button
                  variant="primary"
                  size="md"
                  disabled={retrying}
                  onClick={() => void handleRetryPrediction(selectedEvent.eventId)}
                >
                  <RefreshCw className={`h-3.5 w-3.5 ${retrying ? 'animate-spin' : ''}`} strokeWidth={1.5} />
                  {retrying ? 'Retrying ML...' : 'Retry ML scoring'}
                </Button>
              ) : (
                <Link to={`/app/threats?eventId=${encodeURIComponent(selectedEvent.eventId)}`}>
                  <Button variant="primary" size="md">
                    Inspect ML scoring breakdown
                  </Button>
                </Link>
              )}
              <Button variant="ghost" size="md" onClick={() => setSelectedEvent(null)}>
                Close
              </Button>
            </div>
          </div>
        )}
      </SlideOver>

      <Modal
        open={ingestOpen}
        onClose={() => setIngestOpen(false)}
        title="Record live identity event"
        description="Submits an authentic identity event through Java Spring Boot → H2 → Python ML."
        maxWidthClass="max-w-lg"
      >
        <form onSubmit={handleIngestSubmit} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
            <div>
              <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                Event type
              </label>
              <select
                value={ingestForm.eventType}
                onChange={(e) =>
                  setIngestForm({ ...ingestForm, eventType: e.target.value as IdentityEventType })
                }
                className="w-full h-9 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[13px]"
              >
                <option value="login">Sign-in (login)</option>
                <option value="password_reset">Password reset</option>
                <option value="recovery_change">Recovery update</option>
                <option value="profile_change">Profile update</option>
              </select>
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                Device name
              </label>
              <input
                type="text"
                value={ingestForm.deviceName || ''}
                onChange={(e) => setIngestForm({ ...ingestForm, deviceName: e.target.value })}
                className="w-full h-9 px-3 rounded-[8px] border border-[#E6E6E0] text-[13px]"
              />
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                Location
              </label>
              <input
                type="text"
                value={ingestForm.location || ''}
                onChange={(e) => setIngestForm({ ...ingestForm, location: e.target.value })}
                className="w-full h-9 px-3 rounded-[8px] border border-[#E6E6E0] text-[13px]"
              />
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                IP address
              </label>
              <input
                type="text"
                value={ingestForm.ipAddress || ''}
                onChange={(e) => setIngestForm({ ...ingestForm, ipAddress: e.target.value })}
                className="w-full h-9 px-3 rounded-[8px] border border-[#E6E6E0] font-mono text-[12.5px]"
              />
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                Failed attempts
              </label>
              <input
                type="number"
                min={0}
                value={ingestForm.failedLoginAttempts}
                onChange={(e) =>
                  setIngestForm({ ...ingestForm, failedLoginAttempts: Number(e.target.value) })
                }
                className="w-full h-9 px-3 rounded-[8px] border border-[#E6E6E0] font-mono text-[13px]"
              />
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                Geo velocity (km/h)
              </label>
              <input
                type="number"
                min={0}
                value={ingestForm.geoVelocityKmh}
                onChange={(e) =>
                  setIngestForm({ ...ingestForm, geoVelocityKmh: Number(e.target.value) })
                }
                className="w-full h-9 px-3 rounded-[8px] border border-[#E6E6E0] font-mono text-[13px]"
              />
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                IP risk ({ingestForm.ipRiskScore.toFixed(2)})
              </label>
              <input
                type="range"
                min={0}
                max={1}
                step={0.01}
                value={ingestForm.ipRiskScore}
                onChange={(e) =>
                  setIngestForm({ ...ingestForm, ipRiskScore: Number(e.target.value) })
                }
                className="w-full accent-[#315B48]"
              />
            </div>
            <div>
              <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                Device trust ({ingestForm.deviceTrustScore.toFixed(2)})
              </label>
              <input
                type="range"
                min={0}
                max={1}
                step={0.01}
                value={ingestForm.deviceTrustScore}
                onChange={(e) =>
                  setIngestForm({ ...ingestForm, deviceTrustScore: Number(e.target.value) })
                }
                className="w-full accent-[#315B48]"
              />
            </div>
          </div>

          <div className="flex flex-wrap gap-5 pt-1">
            {[
              ['isNewDevice', 'New device'],
              ['isNewCountry', 'New country'],
              ['mfaSuccess', 'MFA succeeded'],
            ].map(([key, label]) => (
              <label key={key} className="inline-flex items-center gap-2 text-[13px] cursor-pointer">
                <input
                  type="checkbox"
                  checked={Boolean(ingestForm[key as keyof IngestEventPayload])}
                  onChange={(e) =>
                    setIngestForm({ ...ingestForm, [key]: e.target.checked } as IngestEventPayload)
                  }
                  className="h-4 w-4 accent-[#315B48]"
                />
                <span>{label}</span>
              </label>
            ))}
          </div>

          <div className="pt-3 border-t border-[#E6E6E0] flex justify-end gap-2.5">
            <Button type="button" variant="secondary" onClick={() => setIngestOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" disabled={ingesting}>
              {ingesting ? 'Scoring event...' : 'Submit & score'}
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
