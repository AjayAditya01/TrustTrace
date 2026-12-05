import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { ChevronDown, ChevronRight, Info, RefreshCw, ShieldAlert } from 'lucide-react';
import { Panel } from '@/components/ui/Panel';
import { Button } from '@/components/ui/Button';
import { EmptyState } from '@/components/ui/EmptyState';
import { ApiUnavailableBanner } from '@/components/ui/ApiUnavailableBanner';
import { Skeleton } from '@/components/ui/Skeleton';
import { trustTraceApi } from '@/services/trustTraceApi';
import type { ThreatAssessment } from '@/types/api';
import { formatDateTime, formatScore, formatThreshold } from '@/lib/formatters';

export function ScoreBar({
  label,
  value,
  threshold,
  caption,
}: {
  label: string;
  value: number;
  threshold?: number;
  caption: string;
}) {
  const clamped = Math.max(0, Math.min(1, value));
  const crossed = threshold !== undefined && clamped >= threshold;

  return (
    <div>
      <div className="flex items-baseline justify-between gap-4 mb-2">
        <div>
          <p className="text-[13.5px] font-medium text-[#20221F]">{label}</p>
          <p className="text-[12px] text-[#777A73]">{caption}</p>
        </div>
        <span className="text-[20px] font-mono font-medium text-[#20221F] tabular-nums">
          {formatScore(clamped, 4)}
        </span>
      </div>

      <div className="relative h-2.5 w-full rounded-[4px] bg-[#F0F0EC] border border-[#E6E6E0] overflow-visible">
        <div
          className="h-full rounded-[3px] transition-[width] duration-300"
          style={{
            width: `${clamped * 100}%`,
            backgroundColor: crossed ? '#9E473E' : clamped >= 0.35 ? '#A58A60' : '#315B48',
          }}
        />
        {threshold !== undefined && (
          <div
            className="absolute -top-1 -bottom-1 w-[2px] bg-[#20221F]"
            style={{ left: `${Math.max(0, Math.min(1, threshold)) * 100}%` }}
            title={`Configured threshold: ${threshold}`}
          />
        )}
      </div>

      <div className="flex items-center justify-between text-[11px] font-mono text-[#777A73] mt-1.5">
        <span>0.000</span>
        {threshold !== undefined && <span>Threshold {formatThreshold(threshold)}</span>}
        <span>1.000</span>
      </div>
    </div>
  );
}

export function ThreatDetectionPage() {
  const [searchParams] = useSearchParams();
  const initialEventId = searchParams.get('eventId');

  const [assessments, setAssessments] = useState<ThreatAssessment[]>([]);
  const [selectedIndex, setSelectedIndex] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [technicalOpen, setTechnicalOpen] = useState(false);

  const loadAssessments = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      if (initialEventId) {
        const single = await trustTraceApi.getEventThreatAssessment(initialEventId);
        setAssessments([single]);
        setSelectedIndex(0);
      } else {
        const list = await trustTraceApi.getThreatAssessments();
        setAssessments(list);
        setSelectedIndex(0);
      }
    } catch (err) {
      setAssessments([]);
      setError(err instanceof Error ? err.message : 'Unable to fetch threat assessments');
    } finally {
      setLoading(false);
    }
  }, [initialEventId]);

  useEffect(() => {
    void loadAssessments();
  }, [loadAssessments]);

  const active = assessments[selectedIndex] ?? null;

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <p className="text-[12.5px] text-[#777A73]">Machine learning evaluation &amp; signal breakdown</p>
          <h2 className="text-[22px] font-medium tracking-[-0.02em] text-[#20221F] mt-0.5">
            Threat Detection
          </h2>
        </div>

        <div className="flex items-center gap-3">
          {assessments.length > 1 && (
            <select
              aria-label="Select evaluated event"
              value={selectedIndex}
              onChange={(e) => setSelectedIndex(Number(e.target.value))}
              className="h-9 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[13px] font-mono text-[#20221F]"
            >
              {assessments.map((item, idx) => (
                <option key={item.eventId} value={idx}>
                  {item.accountId} · {item.eventId}
                  {item.simulated ? ' (Simulated)' : ''} · {item.riskLevel ?? 'SCORED'} ·{' '}
                  {formatDateTime(item.predictionTimestamp)}
                </option>
              ))}
            </select>
          )}
          <Button variant="secondary" size="sm" onClick={() => void loadAssessments()} disabled={loading}>
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} strokeWidth={1.5} />
            Refresh
          </Button>
        </div>
      </div>

      {/* Uncalibrated score note */}
      <div className="bg-[#FAF9F6] border border-[#E6E6E0] rounded-[12px] px-4 py-3 flex items-start gap-3">
        <Info className="h-4 w-4 text-[#315B48] shrink-0 mt-0.5" strokeWidth={1.5} />
        <p className="text-[13px] text-[#5B5E57] leading-relaxed">
          <span className="font-medium text-[#20221F]">Model calibration note:</span>{' '}
          Scores generated by the Temporal Random Forest are uncalibrated risk assessments (class-1 decision scores), not calibrated probabilities of fraud. Account-level risk reflects the maximum score across the current event and supplied prior event scores.
        </p>
      </div>

      {error && !loading && (
        <ApiUnavailableBanner
          endpoint={initialEventId ? `/api/threats/events/${initialEventId}` : '/api/threats/assessments'}
          message={error}
          onRetry={() => void loadAssessments()}
        />
      )}

      {loading ? (
        <div className="space-y-4">
          <Skeleton className="h-44 w-full" />
          <Skeleton className="h-56 w-full" />
        </div>
      ) : active ? (
        <div className="space-y-6">
          {/* Primary Score Comparison */}
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
            <Panel className="lg:col-span-8 space-y-6" padding="md">
              <div className="flex flex-wrap items-center justify-between gap-3 pb-4 border-b border-[#E6E6E0]">
                <div>
                  <div className="flex items-center gap-2">
                    <p className="text-[12px] font-mono text-[#777A73]">
                      Account {active.accountId} · Event {active.eventId}
                    </p>
                    {active.simulated && (
                      <span className="text-[11px] font-mono px-1.5 py-0.5 rounded bg-[#F0F0EC] text-[#5B5E57]">
                        Simulated
                      </span>
                    )}
                  </div>
                  <p className="text-[15px] font-medium text-[#20221F] mt-0.5">{active.message}</p>
                </div>
                <span
                  className={`inline-flex items-center gap-1.5 rounded-[6px] px-2.5 py-1 text-[12px] font-medium ${
                    active.accountThresholdCrossed
                      ? 'bg-[#F6ECEA] text-[#8B3A32]'
                      : 'bg-[#EEF3F0] text-[#2A523F]'
                  }`}
                >
                  <span
                    className="h-1.5 w-1.5 rounded-full"
                    style={{
                      backgroundColor: active.accountThresholdCrossed ? '#9E473E' : '#315B48',
                    }}
                  />
                  {active.accountThresholdCrossed ? 'Threshold crossed' : 'Below threshold'}
                </span>
              </div>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-8">
                <ScoreBar
                  label="Event-level score"
                  value={active.eventModelScore}
                  caption="Assesses this individual event in isolation with its prior window."
                />
                <ScoreBar
                  label="Account-level score"
                  value={active.accountRiskScore}
                  threshold={active.accountThreshold}
                  caption="Maximum score across current event and supplied account history."
                />
              </div>

              <p className="text-[12.5px] text-[#777A73] pt-2 border-t border-[#E6E6E0]">
                {active.accountAssessmentScope}
              </p>
            </Panel>

            {/* Metadata Panel */}
            <Panel className="lg:col-span-4" padding="md">
              <h3 className="text-[14.5px] font-medium text-[#20221F] mb-4">Model metadata</h3>
              <dl className="divide-y divide-[#E6E6E0] text-[13px]">
                <div className="py-2.5 flex items-center justify-between">
                  <dt className="text-[#777A73]">Model</dt>
                  <dd className="font-medium text-[#20221F]">{active.model}</dd>
                </div>
                <div className="py-2.5 flex items-center justify-between">
                  <dt className="text-[#777A73]">Version</dt>
                  <dd className="font-mono text-[#20221F]">{active.modelVersion}</dd>
                </div>
                <div className="py-2.5 flex items-center justify-between">
                  <dt className="text-[#777A73]">Configured threshold</dt>
                  <dd className="font-mono text-[#20221F]">{formatThreshold(active.accountThreshold)}</dd>
                </div>
                <div className="py-2.5 flex items-center justify-between">
                  <dt className="text-[#777A73]">Threshold crossed</dt>
                  <dd className="font-mono text-[#20221F]">
                    {active.accountThresholdCrossed ? 'Yes' : 'No'}
                  </dd>
                </div>
                <div className="py-2.5 flex items-center justify-between">
                  <dt className="text-[#777A73]">Prediction timestamp</dt>
                  <dd className="font-mono text-[#20221F] text-right">
                    {formatDateTime(active.predictionTimestamp)}
                  </dd>
                </div>
              </dl>
            </Panel>
          </div>

          {/* Historical Feature Summaries & Observed Signals */}
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <Panel padding="md">
              <h3 className="text-[15px] font-medium text-[#20221F]">Observed signals</h3>
              <p className="text-[12.5px] text-[#777A73] mt-0.5 mb-4">
                Direct telemetry captured for this event
              </p>
              <div className="grid grid-cols-2 gap-3">
                {[
                  ['New device', active.observedSignals.new_device ? 'Observed' : 'Known device'],
                  ['New country', active.observedSignals.new_country ? 'Observed' : 'Known region'],
                  ['MFA outcome', active.observedSignals.mfa_failed ? 'Failed / Missing' : 'Verified'],
                  ['Failed attempts', String(active.observedSignals.failed_login_attempts)],
                  ['IP risk score', formatScore(active.observedSignals.ip_risk_score)],
                  ['Device trust score', formatScore(active.observedSignals.device_trust_score)],
                ].map(([label, value]) => (
                  <div
                    key={label}
                    className="rounded-[8px] border border-[#E6E6E0] bg-[#FAF9F6] px-3.5 py-2.5"
                  >
                    <p className="text-[11.5px] text-[#777A73]">{label}</p>
                    <p className="text-[13.5px] font-mono font-medium text-[#20221F] mt-0.5">
                      {value}
                    </p>
                  </div>
                ))}
              </div>
            </Panel>

            <Panel padding="md">
              <h3 className="text-[15px] font-medium text-[#20221F]">Historical feature summary</h3>
              <p className="text-[12.5px] text-[#777A73] mt-0.5 mb-4">
                Sliding windows strictly preceding the event timestamp
              </p>
              <dl className="divide-y divide-[#E6E6E0] text-[13px]">
                {[
                  ['Failed attempts (previous 24h)', active.historicalFeatures.failed_attempts_previous_24h],
                  ['Failed attempts (previous 72h)', active.historicalFeatures.failed_attempts_previous_72h],
                  [
                    'Failed MFA attempts (previous 24h)',
                    active.historicalFeatures.failed_mfa_attempts_24h ?? 0,
                  ],
                  ['Recovery changes (previous 7d)', active.historicalFeatures.recovery_changes_previous_7d],
                  ['Password resets (previous 7d)', active.historicalFeatures.password_resets_previous_7d],
                  ['Profile changes (previous 7d)', active.historicalFeatures.profile_changes_previous_7d],
                  ['Total events (previous 24h)', active.historicalFeatures.events_previous_24h],
                  ['Total events (previous 7d)', active.historicalFeatures.events_previous_7d],
                ].map(([label, value]) => (
                  <div key={String(label)} className="py-2 flex items-center justify-between">
                    <dt className="text-[#5B5E57]">{label}</dt>
                    <dd className="font-mono font-medium text-[#20221F] tabular-nums">{value}</dd>
                  </div>
                ))}
              </dl>
            </Panel>
          </div>

          {/* Expandable Technical Details */}
          <Panel padding="none" className="overflow-hidden">
            <button
              type="button"
              onClick={() => setTechnicalOpen((v) => !v)}
              className="w-full px-6 py-4 flex items-center justify-between text-left hover:bg-[#FAF9F6] transition-colors cursor-pointer"
            >
              <div>
                <p className="text-[14px] font-medium text-[#20221F]">
                  Technical feature vector (19 calculated inputs)
                </p>
                <p className="text-[12px] text-[#777A73]">
                  Inspect exact feature values passed to the Random Forest classifier
                </p>
              </div>
              {technicalOpen ? (
                <ChevronDown className="h-4 w-4 text-[#777A73]" strokeWidth={1.5} />
              ) : (
                <ChevronRight className="h-4 w-4 text-[#777A73]" strokeWidth={1.5} />
              )}
            </button>

            {technicalOpen && (
              <div className="px-6 py-5 border-t border-[#E6E6E0] bg-[#FAF9F6]">
                <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-3">
                  {Object.entries(active.calculatedFeatures).map(([key, val]) => (
                    <div
                      key={key}
                      className="bg-[#FFFFFF] border border-[#E6E6E0] rounded-[8px] px-3 py-2"
                    >
                      <p className="text-[11px] font-mono text-[#777A73] truncate">{key}</p>
                      <p className="text-[13px] font-mono font-medium text-[#20221F] mt-0.5">
                        {typeof val === 'number' ? Number(val.toFixed(4)) : String(val)}
                      </p>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </Panel>
        </div>
      ) : (
        <Panel>
          <EmptyState
            icon={ShieldAlert}
            title="No threat assessments recorded"
            description="Submit an event through the Simulation Lab or wait for the Java backend to persist scored identity events."
          />
        </Panel>
      )}
    </div>
  );
}
