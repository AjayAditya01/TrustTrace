import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useOutletContext } from 'react-router-dom';
import {
  Bell,
  CheckCircle2,
  FlaskConical,
  Play,
  Plus,
  RefreshCw,
  Trash2,
} from 'lucide-react';
import type { AppShellOutletContext } from '@/components/layout/AppShell';
import { Panel } from '@/components/ui/Panel';
import { Button } from '@/components/ui/Button';
import { EmptyState } from '@/components/ui/EmptyState';
import { ApiUnavailableBanner } from '@/components/ui/ApiUnavailableBanner';
import { RiskIndicator, SimulatedBadge } from '@/components/ui/RiskIndicator';
import { ScoreBar } from '@/pages/app/ThreatDetectionPage';
import { useToast } from '@/components/ui/ToastProvider';
import { trustTraceApi } from '@/services/trustTraceApi';
import type {
  HistoricalEventInput,
  IdentityEventType,
  SecurityAlert,
  SimulationHistoryItem,
  SimulationRequest,
  ThreatAssessment,
} from '@/types/api';
import { formatDateTime, formatEventType, formatScore } from '@/lib/formatters';

interface ScenarioPreset {
  key: string;
  label: string;
  summary: string;
  buildRequest: () => SimulationRequest;
}

function isoHoursAgo(hours: number): string {
  return new Date(Date.now() - hours * 3600 * 1000).toISOString().slice(0, 19);
}

const SCENARIOS: ScenarioPreset[] = [
  {
    key: 'normal_login',
    label: 'Normal login',
    summary: 'Known device, familiar region, MFA verified, no prior failed attempts.',
    buildRequest: () => ({
      scenarioKey: 'normal_login',
      accountId: 'SIM_ACC_101',
      eventId: `SIM_EVT_${Date.now().toString().slice(-6)}`,
      timestamp: new Date().toISOString().slice(0, 19),
      eventType: 'login',
      isNewDevice: false,
      isNewCountry: false,
      failedLoginAttempts: 0,
      ipRiskScore: 0.08,
      deviceTrustScore: 0.92,
      geoVelocityKmh: 4,
      mfaSuccess: true,
      lastLoginAt: isoHoursAgo(18),
      history: [
        { timestamp: isoHoursAgo(18), event_type: 'login', failed_login_attempts: 0 },
        { timestamp: isoHoursAgo(64), event_type: 'login', failed_login_attempts: 0 },
      ],
      previousEventScores: [],
    }),
  },
  {
    key: 'new_device_login',
    label: 'New-device login',
    summary: 'Unrecognized device fingerprint from domestic network with verified MFA.',
    buildRequest: () => ({
      scenarioKey: 'new_device_login',
      accountId: 'SIM_ACC_102',
      eventId: `SIM_EVT_${Date.now().toString().slice(-6)}`,
      timestamp: new Date().toISOString().slice(0, 19),
      eventType: 'login',
      isNewDevice: true,
      isNewCountry: false,
      failedLoginAttempts: 1,
      ipRiskScore: 0.34,
      deviceTrustScore: 0.42,
      geoVelocityKmh: 28,
      mfaSuccess: true,
      lastLoginAt: isoHoursAgo(24),
      history: [{ timestamp: isoHoursAgo(24), event_type: 'login', failed_login_attempts: 0 }],
      previousEventScores: [],
    }),
  },
  {
    key: 'foreign_login',
    label: 'Foreign login',
    summary: 'New device and new country with elevated geographic travel velocity.',
    buildRequest: () => ({
      scenarioKey: 'foreign_login',
      accountId: 'SIM_ACC_103',
      eventId: `SIM_EVT_${Date.now().toString().slice(-6)}`,
      timestamp: new Date().toISOString().slice(0, 19),
      eventType: 'login',
      isNewDevice: true,
      isNewCountry: true,
      failedLoginAttempts: 2,
      ipRiskScore: 0.78,
      deviceTrustScore: 0.25,
      geoVelocityKmh: 2400,
      mfaSuccess: false,
      lastLoginAt: isoHoursAgo(6),
      history: [{ timestamp: isoHoursAgo(6), event_type: 'login', failed_login_attempts: 0 }],
      previousEventScores: [],
    }),
  },
  {
    key: 'multiple_failed_attempts',
    label: 'Multiple failed attempts',
    summary: 'Repeated failed authentication attempts in 24h consistent with credential stuffing.',
    buildRequest: () => ({
      scenarioKey: 'multiple_failed_attempts',
      accountId: 'SIM_ACC_104',
      eventId: `SIM_EVT_${Date.now().toString().slice(-6)}`,
      timestamp: new Date().toISOString().slice(0, 19),
      eventType: 'login',
      isNewDevice: true,
      isNewCountry: true,
      failedLoginAttempts: 9,
      ipRiskScore: 0.88,
      deviceTrustScore: 0.18,
      geoVelocityKmh: 1650,
      mfaSuccess: false,
      lastLoginAt: isoHoursAgo(36),
      history: [
        { timestamp: isoHoursAgo(36), event_type: 'login', failed_login_attempts: 0 },
        { timestamp: isoHoursAgo(4), event_type: 'login', failed_login_attempts: 6 },
        { timestamp: isoHoursAgo(1), event_type: 'login', failed_login_attempts: 5 },
      ],
      previousEventScores: [],
    }),
  },
  {
    key: 'suspicious_password_reset',
    label: 'Suspicious password reset',
    summary: 'Password reset initiated shortly after unfamiliar foreign authentication.',
    buildRequest: () => ({
      scenarioKey: 'suspicious_password_reset',
      accountId: 'SIM_ACC_105',
      eventId: `SIM_EVT_${Date.now().toString().slice(-6)}`,
      timestamp: new Date().toISOString().slice(0, 19),
      eventType: 'password_reset',
      isNewDevice: true,
      isNewCountry: true,
      failedLoginAttempts: 3,
      ipRiskScore: 0.82,
      deviceTrustScore: 0.22,
      geoVelocityKmh: 1900,
      mfaSuccess: false,
      lastLoginAt: isoHoursAgo(12),
      history: [
        { timestamp: isoHoursAgo(12), event_type: 'login', failed_login_attempts: 0 },
        { timestamp: isoHoursAgo(2), event_type: 'login', failed_login_attempts: 4 },
      ],
      previousEventScores: [],
    }),
  },
  {
    key: 'recovery_info_modification',
    label: 'Recovery information modification',
    summary: 'Recovery email/phone update following a password reset from a low-trust device.',
    buildRequest: () => ({
      scenarioKey: 'recovery_info_modification',
      accountId: 'SIM_ACC_106',
      eventId: `SIM_EVT_${Date.now().toString().slice(-6)}`,
      timestamp: new Date().toISOString().slice(0, 19),
      eventType: 'recovery_change',
      isNewDevice: true,
      isNewCountry: false,
      failedLoginAttempts: 1,
      ipRiskScore: 0.74,
      deviceTrustScore: 0.28,
      geoVelocityKmh: 820,
      mfaSuccess: false,
      lastLoginAt: isoHoursAgo(20),
      history: [
        { timestamp: isoHoursAgo(20), event_type: 'login', failed_login_attempts: 0 },
        { timestamp: isoHoursAgo(3), event_type: 'password_reset', failed_login_attempts: 2 },
      ],
      previousEventScores: [],
    }),
  },
  {
    key: 'suspicious_event_sequence',
    label: 'Suspicious event sequence',
    summary: 'Multi-stage account takeover chain: failed logins → password reset → recovery change → profile change.',
    buildRequest: () => ({
      scenarioKey: 'suspicious_event_sequence',
      accountId: 'SIM_ACC_107',
      eventId: `SIM_EVT_${Date.now().toString().slice(-6)}`,
      timestamp: new Date().toISOString().slice(0, 19),
      eventType: 'profile_change',
      isNewDevice: true,
      isNewCountry: true,
      failedLoginAttempts: 4,
      ipRiskScore: 0.91,
      deviceTrustScore: 0.14,
      geoVelocityKmh: 3100,
      mfaSuccess: false,
      lastLoginAt: isoHoursAgo(28),
      history: [
        { timestamp: isoHoursAgo(28), event_type: 'login', failed_login_attempts: 0 },
        { timestamp: isoHoursAgo(8), event_type: 'login', failed_login_attempts: 5 },
        { timestamp: isoHoursAgo(5), event_type: 'password_reset', failed_login_attempts: 2 },
        { timestamp: isoHoursAgo(2), event_type: 'recovery_change', failed_login_attempts: 0 },
      ],
      previousEventScores: [],
    }),
  },
];

type PipelineStage = 'idle' | 'submitting' | 'completed' | 'failed';

export function SimulationLabPage() {
  const outletContext = useOutletContext<AppShellOutletContext | undefined>();
  const { pushToast } = useToast();

  const [selectedScenarioKey, setSelectedScenarioKey] = useState<string>(SCENARIOS[0].key);
  const [form, setForm] = useState<SimulationRequest>(() => SCENARIOS[0].buildRequest());

  const [stage, setStage] = useState<PipelineStage>('idle');
  const [result, setResult] = useState<ThreatAssessment | null>(null);
  const [runError, setRunError] = useState<string | null>(null);

  const [historyItems, setHistoryItems] = useState<SimulationHistoryItem[]>([]);
  const [historyLoading, setHistoryLoading] = useState(true);
  const [historyError, setHistoryError] = useState<string | null>(null);

  const [simAlerts, setSimAlerts] = useState<SecurityAlert[]>([]);
  const [simAlertsLoading, setSimAlertsLoading] = useState(true);
  const [simAlertsError, setSimAlertsError] = useState<string | null>(null);
  const [acknowledgingId, setAcknowledgingId] = useState<string | null>(null);

  const loadHistory = useCallback(async () => {
    setHistoryLoading(true);
    setHistoryError(null);
    try {
      const items = await trustTraceApi.getSimulationHistory();
      setHistoryItems(items);
    } catch (err) {
      setHistoryItems([]);
      setHistoryError(err instanceof Error ? err.message : 'Unable to fetch simulation history');
    } finally {
      setHistoryLoading(false);
    }
  }, []);

  const loadSimulationAlerts = useCallback(async () => {
    setSimAlertsLoading(true);
    setSimAlertsError(null);
    try {
      const alerts = await trustTraceApi.getSimulationAlerts();
      setSimAlerts(alerts);
    } catch (err) {
      setSimAlerts([]);
      setSimAlertsError(err instanceof Error ? err.message : 'Unable to fetch simulation alerts');
    } finally {
      setSimAlertsLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadHistory();
    void loadSimulationAlerts();
  }, [loadHistory, loadSimulationAlerts]);

  const handleAcknowledgeSimAlert = async (alertId: string) => {
    setAcknowledgingId(alertId);
    try {
      const updated = await trustTraceApi.acknowledgeAlert(alertId);
      setSimAlerts((prev) => prev.map((a) => (a.alertId === updated.alertId ? updated : a)));
      await loadSimulationAlerts();
      outletContext?.refreshAlerts();
      pushToast({
        title: 'Simulation alert acknowledged',
        description: `${updated.alertId} updated to ${updated.status ?? 'RESOLVED'}.`,
        tone: 'success',
      });
    } catch (err) {
      pushToast({
        title: 'Unable to acknowledge simulation alert',
        description: err instanceof Error ? err.message : 'Java endpoint unavailable',
        tone: 'error',
      });
    } finally {
      setAcknowledgingId(null);
    }
  };

  const handleSelectScenario = (key: string) => {
    const preset = SCENARIOS.find((s) => s.key === key);
    if (!preset) return;
    setSelectedScenarioKey(key);
    setForm(preset.buildRequest());
    setRunError(null);
  };

  const handleAddHistoryEvent = () => {
    setForm((prev) => ({
      ...prev,
      history: [
        ...prev.history,
        {
          timestamp: isoHoursAgo(4),
          event_type: 'login',
          failed_login_attempts: 0,
        },
      ],
    }));
  };

  const handleUpdateHistoryEvent = (
    idx: number,
    patch: Partial<HistoricalEventInput>
  ) => {
    setForm((prev) => ({
      ...prev,
      history: prev.history.map((item, i) => (i === idx ? { ...item, ...patch } : item)),
    }));
  };

  const handleRemoveHistoryEvent = (idx: number) => {
    setForm((prev) => ({
      ...prev,
      history: prev.history.filter((_, i) => i !== idx),
    }));
  };

  const handleRunSimulation = async (e: FormEvent) => {
    e.preventDefault();
    setStage('submitting');
    setRunError(null);
    setResult(null);

    try {
      const assessment = await trustTraceApi.runSimulation(form);
      setResult(assessment);
      setStage('completed');
      setHistoryItems((prev) => [
        {
          simulationId: assessment.eventId,
          scenarioKey: form.scenarioKey,
          executedAt: assessment.predictionTimestamp || new Date().toISOString(),
          request: form,
          assessment,
        },
        ...prev,
      ]);
      pushToast({
        title: 'Simulation scored via Java → ML Engine',
        description: `Event score ${formatScore(assessment.eventModelScore)} · ${
          assessment.accountThresholdCrossed ? 'Threshold crossed' : 'Below threshold'
        }`,
        tone: assessment.accountThresholdCrossed ? 'warning' : 'success',
      });
      if (assessment.accountThresholdCrossed || assessment.riskLevel === 'HIGH') {
        void loadSimulationAlerts();
        outletContext?.refreshAlerts();
      }
    } catch (err) {
      setStage('failed');
      const message =
        err instanceof Error
          ? err.message
          : 'Simulation failed to complete via Java Spring Boot.';
      setRunError(message);
    }
  };

  const activePreset = SCENARIOS.find((s) => s.key === selectedScenarioKey) ?? SCENARIOS[0];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <p className="text-[12.5px] text-[#777A73]">
            Frontend → Java Spring Boot → Python ML → Java → Frontend
          </p>
          <h2 className="text-[22px] font-medium tracking-[-0.02em] text-[#20221F] mt-0.5">
            Simulation Lab
          </h2>
        </div>

        {/* Clean Pipeline Step Indicator */}
        <div className="inline-flex items-center gap-2 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] px-3 py-1.5 text-[12px] font-mono text-[#5B5E57]">
          <span
            className={`h-2 w-2 rounded-full ${
              stage === 'submitting'
                ? 'bg-[#A58A60]'
                : stage === 'completed'
                ? 'bg-[#315B48]'
                : stage === 'failed'
                ? 'bg-[#9E473E]'
                : 'bg-[#9A9D96]'
            }`}
          />
          <span>
            {stage === 'idle' && 'Pipeline ready (/api/simulations/run)'}
            {stage === 'submitting' && 'Executing via Java Spring Boot...'}
            {stage === 'completed' && 'Prediction received from ML Engine'}
            {stage === 'failed' && 'Java simulation endpoint unavailable'}
          </span>
        </div>
      </div>

      {/* Scenario Selector */}
      <Panel padding="md">
        <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
          <h3 className="text-[14.5px] font-medium text-[#20221F]">1. Select scenario preset</h3>
          <span className="text-[12px] text-[#777A73]">{activePreset.summary}</span>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-2.5">
          {SCENARIOS.map((preset) => {
            const active = preset.key === selectedScenarioKey;
            return (
              <button
                key={preset.key}
                type="button"
                onClick={() => handleSelectScenario(preset.key)}
                className={`text-left px-3.5 py-2.5 rounded-[8px] border transition-colors cursor-pointer ${
                  active
                    ? 'bg-[#20231F] text-[#F7F7F4] border-[#20231F]'
                    : 'bg-[#F7F7F4] text-[#20221F] border-[#E6E6E0] hover:bg-[#F0F0EC]'
                }`}
              >
                <p className="text-[13px] font-medium">{preset.label}</p>
                <p
                  className={`text-[11px] font-mono mt-0.5 ${
                    active ? 'text-[#A1A69C]' : 'text-[#777A73]'
                  }`}
                >
                  {preset.key}
                </p>
              </button>
            );
          })}
        </div>
      </Panel>

      {/* Main Split: Configuration Form + Technical Prediction Panel */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        <Panel className="lg:col-span-7" padding="md">
          <form onSubmit={handleRunSimulation} className="space-y-5">
            <div className="flex items-center justify-between pb-3 border-b border-[#E6E6E0]">
              <h3 className="text-[14.5px] font-medium text-[#20221F]">
                2. Configure identity event payload
              </h3>
              <span className="text-[11.5px] font-mono text-[#777A73]">
                IdentityEventRequest
              </span>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                  Account ID
                </label>
                <input
                  type="text"
                  required
                  value={form.accountId}
                  onChange={(e) => setForm({ ...form, accountId: e.target.value })}
                  className="w-full h-9 px-3 rounded-[8px] border border-[#E6E6E0] font-mono text-[13px] text-[#20221F]"
                />
              </div>

              <div>
                <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                  Event type
                </label>
                <select
                  value={form.eventType}
                  onChange={(e) =>
                    setForm({ ...form, eventType: e.target.value as IdentityEventType })
                  }
                  className="w-full h-9 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[13px] text-[#20221F]"
                >
                  <option value="login">login</option>
                  <option value="password_reset">password_reset</option>
                  <option value="recovery_change">recovery_change</option>
                  <option value="profile_change">profile_change</option>
                </select>
              </div>

              <div>
                <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                  Event timestamp (ISO)
                </label>
                <input
                  type="text"
                  required
                  value={form.timestamp}
                  onChange={(e) => setForm({ ...form, timestamp: e.target.value })}
                  className="w-full h-9 px-3 rounded-[8px] border border-[#E6E6E0] font-mono text-[12.5px] text-[#20221F]"
                />
              </div>

              <div>
                <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                  Last login timestamp (ISO)
                </label>
                <input
                  type="text"
                  value={form.lastLoginAt ?? ''}
                  onChange={(e) => setForm({ ...form, lastLoginAt: e.target.value || null })}
                  className="w-full h-9 px-3 rounded-[8px] border border-[#E6E6E0] font-mono text-[12.5px] text-[#20221F]"
                />
              </div>

              <div>
                <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                  Failed login attempts
                </label>
                <input
                  type="number"
                  min={0}
                  value={form.failedLoginAttempts}
                  onChange={(e) =>
                    setForm({ ...form, failedLoginAttempts: Number(e.target.value) })
                  }
                  className="w-full h-9 px-3 rounded-[8px] border border-[#E6E6E0] font-mono text-[13px] text-[#20221F]"
                />
              </div>

              <div>
                <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                  Geo velocity (km/h)
                </label>
                <input
                  type="number"
                  min={0}
                  step="1"
                  value={form.geoVelocityKmh}
                  onChange={(e) => setForm({ ...form, geoVelocityKmh: Number(e.target.value) })}
                  className="w-full h-9 px-3 rounded-[8px] border border-[#E6E6E0] font-mono text-[13px] text-[#20221F]"
                />
              </div>

              <div>
                <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                  IP risk score ({form.ipRiskScore.toFixed(2)})
                </label>
                <input
                  type="range"
                  min={0}
                  max={1}
                  step={0.01}
                  value={form.ipRiskScore}
                  onChange={(e) => setForm({ ...form, ipRiskScore: Number(e.target.value) })}
                  className="w-full accent-[#315B48]"
                />
              </div>

              <div>
                <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                  Device trust score ({form.deviceTrustScore.toFixed(2)})
                </label>
                <input
                  type="range"
                  min={0}
                  max={1}
                  step={0.01}
                  value={form.deviceTrustScore}
                  onChange={(e) => setForm({ ...form, deviceTrustScore: Number(e.target.value) })}
                  className="w-full accent-[#315B48]"
                />
              </div>
            </div>

            {/* Boolean Flags */}
            <div className="flex flex-wrap gap-6 pt-1">
              {[
                ['isNewDevice', 'New device'],
                ['isNewCountry', 'New country'],
                ['mfaSuccess', 'MFA succeeded'],
              ].map(([key, label]) => (
                <label key={key} className="inline-flex items-center gap-2 text-[13px] text-[#20221F] cursor-pointer">
                  <input
                    type="checkbox"
                    checked={Boolean(form[key as keyof SimulationRequest])}
                    onChange={(e) =>
                      setForm({ ...form, [key]: e.target.checked } as SimulationRequest)
                    }
                    className="h-4 w-4 rounded border-[#D5D5CD] accent-[#315B48]"
                  />
                  <span>{label}</span>
                </label>
              ))}
            </div>

            {/* Prior History Sequence */}
            <div className="pt-4 border-t border-[#E6E6E0]">
              <div className="flex items-center justify-between mb-3">
                <div>
                  <p className="text-[13px] font-medium text-[#20221F]">
                    Prior account history ({form.history.length})
                  </p>
                  <p className="text-[11.5px] text-[#777A73]">
                    Events occurring strictly prior to the current timestamp
                  </p>
                </div>
                <Button type="button" variant="secondary" size="sm" onClick={handleAddHistoryEvent}>
                  <Plus className="h-3.5 w-3.5" strokeWidth={1.5} />
                  Add prior event
                </Button>
              </div>

              <div className="space-y-2 max-h-[210px] overflow-y-auto pr-1">
                {form.history.map((evt, idx) => (
                  <div
                    key={idx}
                    className="grid grid-cols-12 gap-2 items-center bg-[#FAF9F6] border border-[#E6E6E0] rounded-[8px] p-2"
                  >
                    <input
                      type="text"
                      value={evt.timestamp}
                      onChange={(e) =>
                        handleUpdateHistoryEvent(idx, { timestamp: e.target.value })
                      }
                      aria-label="Prior event timestamp"
                      className="col-span-5 h-8 px-2 rounded-[6px] border border-[#E6E6E0] bg-[#FFFFFF] font-mono text-[11.5px]"
                    />
                    <select
                      value={evt.event_type}
                      onChange={(e) =>
                        handleUpdateHistoryEvent(idx, {
                          event_type: e.target.value as IdentityEventType,
                        })
                      }
                      aria-label="Prior event type"
                      className="col-span-4 h-8 px-2 rounded-[6px] border border-[#E6E6E0] bg-[#FFFFFF] text-[12px]"
                    >
                      <option value="login">login</option>
                      <option value="password_reset">password_reset</option>
                      <option value="recovery_change">recovery_change</option>
                      <option value="profile_change">profile_change</option>
                    </select>
                    <input
                      type="number"
                      min={0}
                      value={evt.failed_login_attempts}
                      onChange={(e) =>
                        handleUpdateHistoryEvent(idx, {
                          failed_login_attempts: Number(e.target.value),
                        })
                      }
                      aria-label="Prior failed attempts"
                      className="col-span-2 h-8 px-2 rounded-[6px] border border-[#E6E6E0] bg-[#FFFFFF] font-mono text-[12px]"
                    />
                    <button
                      type="button"
                      onClick={() => handleRemoveHistoryEvent(idx)}
                      aria-label="Remove prior event"
                      className="col-span-1 h-8 flex items-center justify-center text-[#777A73] hover:text-[#9E473E] cursor-pointer"
                    >
                      <Trash2 className="h-3.5 w-3.5" strokeWidth={1.5} />
                    </button>
                  </div>
                ))}
              </div>
            </div>

            <div className="pt-2 flex items-center justify-between gap-4">
              <p className="text-[12px] text-[#777A73]">
                Dispatches to <span className="font-mono">POST /api/simulations/run</span>
              </p>
              <Button type="submit" variant="primary" size="lg" disabled={stage === 'submitting'}>
                <Play className="h-3.5 w-3.5" strokeWidth={1.5} />
                {stage === 'submitting' ? 'Running simulation...' : 'Execute simulation'}
              </Button>
            </div>
          </form>
        </Panel>

        {/* Technical Prediction Output Panel */}
        <div className="lg:col-span-5 space-y-5">
          <div className="bg-[#20231F] text-[#F7F7F4] border border-[#20231F] rounded-[12px] p-6">
            <div className="flex items-center justify-between pb-3 mb-4 border-b border-white/10">
              <div>
                <p className="text-[11.5px] font-mono text-[#8A947A]">3. Prediction response</p>
                <h3 className="text-[15px] font-medium mt-0.5">Live ML output</h3>
              </div>
              <span className="text-[11px] font-mono text-[#A1A69C]">Java → Python ML</span>
            </div>

            {/* Clean Progress Indicator */}
            {stage === 'submitting' && (
              <div className="py-8 space-y-3">
                <div className="h-1.5 w-full rounded-full bg-white/10 overflow-hidden">
                  <div className="h-full w-2/3 bg-[#8A947A] rounded-full transition-all duration-300" />
                </div>
                <p className="text-[12.5px] font-mono text-[#C6C9C1]">
                  Waiting for Java Spring Boot orchestration and Random Forest scoring...
                </p>
              </div>
            )}

            {stage === 'idle' && (
              <div className="py-8 text-center">
                <FlaskConical className="h-6 w-6 text-[#8A947A] mx-auto mb-2.5" strokeWidth={1.5} />
                <p className="text-[13.5px] text-[#E4E5E0]">No simulation executed yet</p>
                <p className="text-[12.5px] text-[#A1A69C] mt-1">
                  Configure a scenario and execute to inspect real ML scoring from the Java backend.
                </p>
              </div>
            )}

            {stage === 'failed' && runError && (
              <div className="rounded-[10px] bg-[#2B2523] border border-[#9E473E]/40 p-4 text-[13px]">
                <p className="font-medium text-[#F3D7D4]">Simulation execution failed</p>
                <p className="text-[#C6C9C1] mt-1 leading-relaxed">{runError}</p>
                <p className="text-[11.5px] font-mono text-[#A1A69C] mt-2">
                  No synthetic fallback score was generated.
                </p>
              </div>
            )}

            {stage === 'completed' && result && (
              <div className="space-y-4">
                <div className="flex items-center justify-between">
                  <span className="inline-flex items-center gap-1.5 text-[12.5px] font-medium text-[#C6C9C1]">
                    <CheckCircle2 className="h-4 w-4 text-[#8A947A]" strokeWidth={1.5} />
                    {result.model} ({result.modelVersion})
                  </span>
                  <span
                    className={`px-2 py-0.5 rounded text-[11.5px] font-mono ${
                      result.accountThresholdCrossed
                        ? 'bg-[#9E473E]/25 text-[#F3D7D4]'
                        : 'bg-[#315B48]/40 text-[#CDE0D6]'
                    }`}
                  >
                    {result.accountThresholdCrossed ? 'THRESHOLD CROSSED' : 'BELOW THRESHOLD'}
                  </span>
                </div>

                <div className="bg-[#FFFFFF] text-[#20221F] rounded-[10px] p-4 space-y-5">
                  <ScoreBar
                    label="Event score"
                    value={result.eventModelScore}
                    caption="Current event assessment"
                  />
                  <ScoreBar
                    label="Account score"
                    value={result.accountRiskScore}
                    threshold={result.accountThreshold}
                    caption="Maximum score across supplied window"
                  />
                </div>

                <p className="text-[12.5px] text-[#C6C9C1] leading-relaxed">{result.message}</p>
              </div>
            )}
          </div>

          {runError && (
            <ApiUnavailableBanner
              compact
              endpoint="POST /api/simulations/run"
              message={runError}
            />
          )}
        </div>
      </div>

      {/* Simulation Alerts */}
      <Panel padding="none" className="overflow-hidden">
        <div className="px-6 py-4 border-b border-[#E6E6E0] flex items-center justify-between">
          <div>
            <h3 className="text-[15px] font-medium text-[#20221F]">Simulation alerts</h3>
            <p className="text-[12.5px] text-[#777A73]">
              Alerts generated by your simulated runs (isolated from live admin notifications and genuine incidents)
            </p>
          </div>
          <Button
            variant="secondary"
            size="sm"
            onClick={() => void loadSimulationAlerts()}
            disabled={simAlertsLoading}
          >
            <RefreshCw className={`h-3.5 w-3.5 ${simAlertsLoading ? 'animate-spin' : ''}`} strokeWidth={1.5} />
            Refresh
          </Button>
        </div>

        {simAlertsError && !simAlertsLoading && simAlerts.length === 0 ? (
          <div className="p-5">
            <ApiUnavailableBanner
              compact
              endpoint="/api/simulations/alerts"
              message={simAlertsError}
              onRetry={() => void loadSimulationAlerts()}
            />
          </div>
        ) : simAlerts.length > 0 ? (
          <div className="divide-y divide-[#E6E6E0]">
            {simAlerts.map((alert) => (
              <div
                key={alert.alertId}
                className="px-6 py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4 hover:bg-[#FAF9F6]"
              >
                <div className="space-y-1 min-w-0">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-mono text-[12px] font-medium text-[#20221F]">
                      {alert.alertId}
                    </span>
                    <SimulatedBadge />
                    <RiskIndicator level={alert.severity} subtle />
                    <span className="text-[11.5px] font-mono text-[#777A73]">
                      {alert.accountId} · {formatDateTime(alert.createdAt)}
                    </span>
                  </div>
                  <p className="text-[13.5px] font-medium text-[#20221F]">{alert.title}</p>
                  <p className="text-[12.5px] text-[#5B5E57] leading-relaxed">{alert.description}</p>
                </div>

                <div className="flex items-center gap-3 shrink-0">
                  <span
                    className={`text-[11.5px] font-mono px-2 py-0.5 rounded ${
                      alert.status === 'RESOLVED'
                        ? 'bg-[#EEF3F0] text-[#2A523F]'
                        : alert.status === 'INVESTIGATING'
                        ? 'bg-[#F6F1E7] text-[#7A6139]'
                        : alert.status === 'FALSE_POSITIVE'
                        ? 'bg-[#F0F0EC] text-[#5D6059]'
                        : 'bg-[#F6ECEA] text-[#8B3A32]'
                    }`}
                  >
                    {alert.status ?? 'NEW'}
                  </span>
                  {(alert.status === 'NEW' || alert.status === 'INVESTIGATING' || !alert.acknowledged) &&
                    alert.status !== 'RESOLVED' &&
                    alert.status !== 'FALSE_POSITIVE' && (
                      <Button
                        variant="secondary"
                        size="sm"
                        disabled={acknowledgingId === alert.alertId}
                        onClick={() => void handleAcknowledgeSimAlert(alert.alertId)}
                      >
                        {acknowledgingId === alert.alertId ? 'Acknowledging...' : 'Acknowledge'}
                      </Button>
                    )}
                </div>
              </div>
            ))}
          </div>
        ) : (
          <EmptyState
            icon={Bell}
            title="No simulation alerts generated"
            description="High-risk or threshold-crossing simulations generate persisted simulated alerts here without polluting genuine incidents."
          />
        )}
      </Panel>

      {/* Simulation Event History */}
      <Panel padding="none" className="overflow-hidden">
        <div className="px-6 py-4 border-b border-[#E6E6E0] flex items-center justify-between">
          <div>
            <h3 className="text-[15px] font-medium text-[#20221F]">Simulation execution history</h3>
            <p className="text-[12.5px] text-[#777A73]">
              Persisted runs returned by the Java simulation controller
            </p>
          </div>
          <Button variant="secondary" size="sm" onClick={() => void loadHistory()} disabled={historyLoading}>
            <RefreshCw className={`h-3.5 w-3.5 ${historyLoading ? 'animate-spin' : ''}`} strokeWidth={1.5} />
            Refresh
          </Button>
        </div>

        {historyError && !historyLoading && historyItems.length === 0 ? (
          <div className="p-5">
            <ApiUnavailableBanner
              compact
              endpoint="/api/simulations/history"
              message={historyError}
              onRetry={() => void loadHistory()}
            />
          </div>
        ) : historyItems.length > 0 ? (
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-[#E6E6E0] bg-[#FAF9F6] text-[12px] text-[#777A73]">
                  <th className="px-5 py-3 font-medium">Scenario</th>
                  <th className="px-5 py-3 font-medium">Event type</th>
                  <th className="px-5 py-3 font-medium">Event score</th>
                  <th className="px-5 py-3 font-medium">Account score</th>
                  <th className="px-5 py-3 font-medium">Threshold crossed</th>
                  <th className="px-5 py-3 font-medium text-right">Executed</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E6E6E0] text-[13px]">
                {historyItems.map((item) => (
                  <tr key={item.simulationId} className="hover:bg-[#F7F7F4]">
                    <td className="px-5 py-3 font-mono text-[12.5px]">{item.scenarioKey}</td>
                    <td className="px-5 py-3">{formatEventType(item.request.eventType)}</td>
                    <td className="px-5 py-3 font-mono">{formatScore(item.assessment.eventModelScore, 4)}</td>
                    <td className="px-5 py-3 font-mono">{formatScore(item.assessment.accountRiskScore, 4)}</td>
                    <td className="px-5 py-3 font-mono">
                      {item.assessment.accountThresholdCrossed ? 'Yes' : 'No'}
                    </td>
                    <td className="px-5 py-3 font-mono text-right text-[#777A73]">
                      {formatDateTime(item.executedAt)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <EmptyState
            icon={FlaskConical}
            title="No simulation runs recorded"
            description="Execute any of the 7 scenarios above once the Java Spring Boot simulation endpoint is available."
          />
        )}
      </Panel>
    </div>
  );
}
