import { useCallback, useEffect, useState } from 'react';
import { useOutletContext } from 'react-router-dom';
import { AlertTriangle, RefreshCw } from 'lucide-react';
import type { AppShellOutletContext } from '@/components/layout/AppShell';
import { Panel } from '@/components/ui/Panel';
import { Button } from '@/components/ui/Button';
import { DataTable, type ColumnDef } from '@/components/ui/DataTable';
import { IncidentStatusPill, RiskIndicator, SimulatedBadge } from '@/components/ui/RiskIndicator';
import { SlideOver } from '@/components/ui/SlideOver';
import { EmptyState } from '@/components/ui/EmptyState';
import { ApiUnavailableBanner } from '@/components/ui/ApiUnavailableBanner';
import { TableSkeleton } from '@/components/ui/Skeleton';
import { useToast } from '@/components/ui/ToastProvider';
import { trustTraceApi } from '@/services/trustTraceApi';
import type { IncidentRecord, IncidentStatus } from '@/types/api';
import { formatDateTime, formatEventType, formatScore } from '@/lib/formatters';

export function IncidentsPage() {
  const { globalSearch } = useOutletContext<AppShellOutletContext>();
  const { pushToast } = useToast();

  const [statusFilter, setStatusFilter] = useState('ALL');
  const [severityFilter, setSeverityFilter] = useState('ALL');
  const [incidents, setIncidents] = useState<IncidentRecord[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selectedIncident, setSelectedIncident] = useState<IncidentRecord | null>(null);
  const [notesDraft, setNotesDraft] = useState('');
  const [updatingStatus, setUpdatingStatus] = useState(false);

  const loadIncidents = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await trustTraceApi.getIncidents({
        status: statusFilter,
        severity: severityFilter,
        search: globalSearch.trim() || undefined,
      });
      setIncidents(data);
    } catch (err) {
      setIncidents([]);
      setError(err instanceof Error ? err.message : 'Unable to fetch incidents');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, severityFilter, globalSearch]);

  useEffect(() => {
    void loadIncidents();
  }, [loadIncidents]);

  const handleOpenDetail = async (incident: IncidentRecord) => {
    setSelectedIncident(incident);
    setNotesDraft(incident.notes || '');
    try {
      const detail = await trustTraceApi.getIncidentDetail(incident.incidentId);
      setSelectedIncident(detail);
      setNotesDraft(detail.notes || '');
    } catch {
      // Keep summary record open if detail endpoint fails
    }
  };

  const handleTransition = async (nextStatus: IncidentStatus) => {
    if (!selectedIncident) return;
    setUpdatingStatus(true);
    try {
      const updated = await trustTraceApi.updateIncidentStatus(
        selectedIncident.incidentId,
        nextStatus,
        notesDraft
      );
      setSelectedIncident(updated);
      setNotesDraft(updated.notes || '');
      setIncidents((prev) =>
        prev.map((item) => (item.incidentId === updated.incidentId ? updated : item))
      );
      pushToast({
        title: 'Incident status updated',
        description: `${updated.incidentId} marked as ${nextStatus.toLowerCase().replace('_', ' ')}.`,
        tone: 'success',
      });
    } catch (err) {
      pushToast({
        title: 'Unable to update incident',
        description: err instanceof Error ? err.message : 'Java endpoint unavailable',
        tone: 'error',
      });
    } finally {
      setUpdatingStatus(false);
    }
  };

  const columns: ColumnDef<IncidentRecord>[] = [
    {
      key: 'incidentId',
      header: 'Incident ID',
      render: (row) => (
        <div className="flex items-center gap-2">
          <span className="font-mono text-[13px] font-medium text-[#20221F]">{row.incidentId}</span>
          {row.simulated && <SimulatedBadge />}
        </div>
      ),
    },
    {
      key: 'severity',
      header: 'Severity',
      render: (row) => <RiskIndicator level={row.severity} subtle />,
    },
    {
      key: 'accountId',
      header: 'Related account',
      render: (row) => (
        <div>
          <p className="font-mono text-[13px] text-[#20221F]">{row.accountId}</p>
          {row.accountEmail && <p className="text-[12px] text-[#777A73]">{row.accountEmail}</p>}
        </div>
      ),
    },
    {
      key: 'eventCount',
      header: 'Event count',
      align: 'right',
      render: (row) => <span className="font-mono tabular-nums">{row.eventCount}</span>,
    },
    {
      key: 'status',
      header: 'Status',
      render: (row) => <IncidentStatusPill status={row.status} />,
    },
    {
      key: 'createdAt',
      header: 'Created',
      align: 'right',
      render: (row) => (
        <span className="font-mono text-[12.5px] text-[#5B5E57]">
          {formatDateTime(row.createdAt)}
        </span>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <p className="text-[12.5px] text-[#777A73]">Genuine correlated threshold escalations</p>
          <h2 className="text-[22px] font-medium tracking-[-0.02em] text-[#20221F] mt-0.5">
            Incident Center
          </h2>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <select
            aria-label="Filter by incident status"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="h-9 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[13px] text-[#20221F]"
          >
            <option value="ALL">All statuses</option>
            <option value="OPEN">Open</option>
            <option value="INVESTIGATING">Investigating</option>
            <option value="ESCALATED">Escalated</option>
            <option value="RESOLVED">Resolved</option>
            <option value="FALSE_POSITIVE">False positive</option>
          </select>

          <select
            aria-label="Filter by severity"
            value={severityFilter}
            onChange={(e) => setSeverityFilter(e.target.value)}
            className="h-9 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[13px] text-[#20221F]"
          >
            <option value="ALL">All severities</option>
            <option value="LOW">Low</option>
            <option value="MEDIUM">Medium</option>
            <option value="HIGH">High</option>
            <option value="CRITICAL">Critical</option>
          </select>

          <Button variant="secondary" size="sm" onClick={() => void loadIncidents()} disabled={loading}>
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} strokeWidth={1.5} />
            Refresh
          </Button>
        </div>
      </div>

      {error && !loading && (
        <ApiUnavailableBanner
          endpoint="/api/incidents"
          message={error}
          onRetry={() => void loadIncidents()}
        />
      )}

      <Panel padding="none" className="overflow-hidden">
        {loading ? (
          <TableSkeleton rows={6} cols={6} />
        ) : incidents.length > 0 ? (
          <DataTable
            columns={columns}
            data={incidents}
            rowKey={(row) => row.incidentId}
            selectedKey={selectedIncident?.incidentId ?? null}
            onRowClick={(row) => void handleOpenDetail(row)}
          />
        ) : (
          <EmptyState
            icon={AlertTriangle}
            title="No incidents in queue"
            description="Incidents are generated by the Java backend when genuine account activity crosses risk thresholds."
          />
        )}
      </Panel>

      {/* Investigation Drawer */}
      <SlideOver
        open={selectedIncident !== null}
        onClose={() => setSelectedIncident(null)}
        title={selectedIncident ? `Incident ${selectedIncident.incidentId}` : 'Incident'}
        subtitle={selectedIncident ? `Account ${selectedIncident.accountId}` : undefined}
      >
        {selectedIncident && (
          <div className="space-y-6">
            <div className="flex items-center justify-between pb-4 border-b border-[#E6E6E0]">
              <div className="flex items-center gap-2">
                <RiskIndicator level={selectedIncident.severity} />
                {selectedIncident.simulated && <SimulatedBadge />}
              </div>
              <IncidentStatusPill status={selectedIncident.status} />
            </div>

            {selectedIncident.summary && (
              <div>
                <p className="text-[12px] text-[#777A73] mb-1">Summary</p>
                <p className="text-[13.5px] text-[#20221F] leading-relaxed">
                  {selectedIncident.summary}
                </p>
              </div>
            )}

            <dl className="divide-y divide-[#E6E6E0] text-[13px]">
              <div className="py-2.5 flex justify-between">
                <dt className="text-[#777A73]">Correlated events</dt>
                <dd className="font-mono text-[#20221F]">{selectedIncident.eventCount}</dd>
              </div>
              <div className="py-2.5 flex justify-between">
                <dt className="text-[#777A73]">Max account score</dt>
                <dd className="font-mono text-[#20221F]">
                  {formatScore(selectedIncident.maxAccountRiskScore)}
                </dd>
              </div>
              <div className="py-2.5 flex justify-between">
                <dt className="text-[#777A73]">Created</dt>
                <dd className="font-mono text-[#20221F]">{formatDateTime(selectedIncident.createdAt)}</dd>
              </div>
            </dl>

            {/* Investigation Notes & Actions */}
            <div className="pt-2 border-t border-[#E6E6E0] space-y-4">
              <div>
                <label className="block text-[12.5px] font-medium text-[#20221F] mb-1.5">
                  Investigation notes (Admin)
                </label>
                <textarea
                  rows={3}
                  value={notesDraft}
                  onChange={(e) => setNotesDraft(e.target.value)}
                  placeholder="Document triage findings or analyst verification..."
                  className="w-full p-2.5 rounded-[8px] border border-[#E6E6E0] bg-[#FAF9F6] text-[13px] text-[#20221F] focus:outline-none focus:bg-[#FFFFFF] focus:border-[#315B48]"
                />
              </div>
              <div>
                <p className="text-[12.5px] font-medium text-[#20221F] mb-2.5">
                  Investigation actions
                </p>
                <div className="grid grid-cols-2 gap-2.5">
                  <Button
                    variant="secondary"
                    size="sm"
                    disabled={updatingStatus}
                    onClick={() => void handleTransition('INVESTIGATING')}
                  >
                    Save &amp; investigate
                  </Button>
                  <Button
                    variant="secondary"
                    size="sm"
                    disabled={updatingStatus}
                    onClick={() => void handleTransition('ESCALATED')}
                  >
                    Escalate
                  </Button>
                  <Button
                    variant="primary"
                    size="sm"
                    disabled={updatingStatus}
                    onClick={() => void handleTransition('RESOLVED')}
                  >
                    Resolve incident
                  </Button>
                  <Button
                    variant="ghost"
                    size="sm"
                    disabled={updatingStatus}
                    onClick={() => void handleTransition('FALSE_POSITIVE')}
                  >
                    Mark false positive
                  </Button>
                </div>
              </div>
            </div>

            {selectedIncident.correlatedEvents && selectedIncident.correlatedEvents.length > 0 && (
              <div className="pt-4 border-t border-[#E6E6E0]">
                <p className="text-[12.5px] font-medium text-[#20221F] mb-3">
                  Correlated timeline
                </p>
                <div className="space-y-2">
                  {selectedIncident.correlatedEvents.map((evt) => (
                    <div
                      key={evt.eventId}
                      className="rounded-[8px] border border-[#E6E6E0] bg-[#FAF9F6] p-3 flex items-center justify-between gap-3"
                    >
                      <div>
                        <div className="flex items-center gap-2">
                          <p className="text-[13px] font-medium text-[#20221F]">
                            {formatEventType(evt.eventType)}
                          </p>
                          {evt.simulated && <SimulatedBadge />}
                        </div>
                        <p className="text-[11.5px] font-mono text-[#777A73]">
                          {formatDateTime(evt.timestamp)}
                        </p>
                      </div>
                      <RiskIndicator level={evt.riskStatus} subtle />
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>
        )}
      </SlideOver>
    </div>
  );
}
