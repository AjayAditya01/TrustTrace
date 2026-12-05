import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { CheckCircle2, LogOut, RefreshCw, Save, Server } from 'lucide-react';
import { Panel } from '@/components/ui/Panel';
import { Button } from '@/components/ui/Button';
import { Modal } from '@/components/ui/Modal';
import { ApiUnavailableBanner } from '@/components/ui/ApiUnavailableBanner';
import { Skeleton } from '@/components/ui/Skeleton';
import { useToast } from '@/components/ui/ToastProvider';
import { useAuth } from '@/context/AuthContext';
import { getApiBaseUrl } from '@/services/apiClient';
import { trustTraceApi } from '@/services/trustTraceApi';
import type { BackendHealthStatus, SecuritySettings, UserProfile } from '@/types/api';
import { formatDateTime, formatThreshold } from '@/lib/formatters';

export function SettingsPage() {
  const { user, logout } = useAuth();
  const { pushToast } = useToast();

  const [settings, setSettings] = useState<SecuritySettings | null>(null);
  const [health, setHealth] = useState<BackendHealthStatus | null>(null);
  const [adminUsers, setAdminUsers] = useState<UserProfile[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [confirmSignOutAll, setConfirmSignOutAll] = useState(false);

  const loadSettings = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [settingsData, healthData] = await Promise.allSettled([
        trustTraceApi.getSettings(),
        trustTraceApi.getSystemHealth(),
      ]);

      if (settingsData.status === 'fulfilled') {
        setSettings(settingsData.value);
      } else {
        setSettings(null);
        setError(
          settingsData.reason instanceof Error
            ? settingsData.reason.message
            : 'Unable to fetch settings'
        );
      }

      if (healthData.status === 'fulfilled') {
        setHealth(healthData.value);
      } else {
        setHealth({
          javaBackendReachable: false,
          checkedAt: new Date().toISOString(),
          message:
            healthData.reason instanceof Error
              ? healthData.reason.message
              : 'Health endpoint unreachable',
        });
      }

      if (user?.role === 'ADMIN') {
        try {
          const users = await trustTraceApi.listUsers();
          setAdminUsers(users);
        } catch {
          setAdminUsers([]);
        }
      }
    } finally {
      setLoading(false);
    }
  }, [user?.role]);

  const handleAdminUserUpdate = async (publicId: string, patch: { role?: string; status?: string }) => {
    try {
      const updated = await trustTraceApi.updateUserRoleStatus(publicId, patch);
      setAdminUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
      pushToast({
        title: 'User updated',
        description: `${updated.email} · ${updated.role} (${updated.status})`,
        tone: 'success',
      });
    } catch (err) {
      pushToast({
        title: 'Unable to update user',
        description: err instanceof Error ? err.message : 'Request failed',
        tone: 'error',
      });
    }
  };

  useEffect(() => {
    void loadSettings();
  }, [loadSettings]);

  const handleSave = async (e: FormEvent) => {
    e.preventDefault();
    if (!settings) return;
    setSaving(true);
    try {
      const updated = await trustTraceApi.updateSettings(settings);
      setSettings(updated);
      pushToast({
        title: 'Settings saved',
        description: 'Notification and session preferences updated in Java backend.',
        tone: 'success',
      });
    } catch (err) {
      pushToast({
        title: 'Unable to save settings',
        description: err instanceof Error ? err.message : 'Java endpoint unavailable',
        tone: 'error',
      });
    } finally {
      setSaving(false);
    }
  };

  const handleLogoutAll = async () => {
    try {
      await trustTraceApi.logoutAllSessions();
      await logout();
      pushToast({
        title: 'All sessions terminated',
        tone: 'neutral',
      });
    } catch (err) {
      pushToast({
        title: 'Unable to terminate sessions',
        description: err instanceof Error ? err.message : 'Java endpoint unavailable',
        tone: 'error',
      });
    } finally {
      setConfirmSignOutAll(false);
    }
  };

  return (
    <div className="space-y-6 max-w-[920px]">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <p className="text-[12.5px] text-[#777A73]">Account preferences &amp; backend diagnostics</p>
          <h2 className="text-[22px] font-medium tracking-[-0.02em] text-[#20221F] mt-0.5">
            Settings
          </h2>
        </div>
        <Button variant="secondary" size="sm" onClick={() => void loadSettings()} disabled={loading}>
          <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} strokeWidth={1.5} />
          Check connectivity
        </Button>
      </div>

      {/* Java Backend Connectivity Panel */}
      <Panel padding="md">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div className="flex items-start gap-3">
            <div className="h-9 w-9 rounded-[8px] bg-[#F0F0EC] border border-[#E6E6E0] flex items-center justify-center text-[#20221F]">
              <Server className="h-4 w-4" strokeWidth={1.5} />
            </div>
            <div>
              <p className="text-[14px] font-medium text-[#20221F]">
                Java Spring Boot REST Gateway
              </p>
              <p className="text-[12.5px] font-mono text-[#777A73] mt-0.5">
                Base URL: {getApiBaseUrl()}
              </p>
              {health?.checkedAt && (
                <p className="text-[12px] text-[#777A73] mt-1">
                  Last checked {formatDateTime(health.checkedAt)}
                </p>
              )}
            </div>
          </div>

          <div className="flex items-center gap-2">
            {health?.javaBackendReachable ? (
              <span className="inline-flex items-center gap-1.5 rounded-[6px] px-2.5 py-1 text-[12px] font-medium bg-[#EEF3F0] text-[#2A523F]">
                <CheckCircle2 className="h-3.5 w-3.5" strokeWidth={1.5} />
                Connected {health.identityModelVersion ? `· ML v${health.identityModelVersion}` : ''}
              </span>
            ) : (
              <span className="inline-flex items-center gap-1.5 rounded-[6px] px-2.5 py-1 text-[12px] font-medium bg-[#F6F1E7] text-[#856A40]">
                <span className="h-1.5 w-1.5 rounded-full bg-[#A58A60]" />
                Disconnected
              </span>
            )}
          </div>
        </div>
      </Panel>

      {/* Operator Profile */}
      <Panel padding="md">
        <h3 className="text-[15px] font-medium text-[#20221F] mb-4">Operator profile</h3>
        <dl className="divide-y divide-[#E6E6E0] text-[13.5px]">
          <div className="py-2.5 flex justify-between gap-4">
            <dt className="text-[#777A73]">Name</dt>
            <dd className="text-[#20221F] font-medium">{user?.fullName || '—'}</dd>
          </div>
          <div className="py-2.5 flex justify-between gap-4">
            <dt className="text-[#777A73]">Email</dt>
            <dd className="font-mono text-[13px] text-[#20221F]">{user?.email || '—'}</dd>
          </div>
          <div className="py-2.5 flex justify-between gap-4">
            <dt className="text-[#777A73]">Role</dt>
            <dd className="font-mono text-[13px] text-[#315B48]">{user?.role || '—'}</dd>
          </div>
        </dl>
      </Panel>

      {error && !loading && (
        <ApiUnavailableBanner
          endpoint="/api/settings"
          message={error}
          onRetry={() => void loadSettings()}
        />
      )}

      {/* Alert & Session Settings Form */}
      {loading ? (
        <Skeleton className="h-56 w-full" />
      ) : (
        settings && (
          <Panel padding="md">
            <form onSubmit={handleSave} className="space-y-5">
              <div className="pb-3 border-b border-[#E6E6E0]">
                <h3 className="text-[15px] font-medium text-[#20221F]">
                  Alerting &amp; threshold policy
                </h3>
                <p className="text-[12.5px] text-[#777A73] mt-0.5">
                  Persisted through Java Spring Boot settings service
                </p>
              </div>

              <div className="space-y-3.5">
                <label className="flex items-center justify-between gap-4 cursor-pointer">
                  <div>
                    <p className="text-[13.5px] font-medium text-[#20221F]">
                      Email security notifications
                    </p>
                    <p className="text-[12px] text-[#777A73]">
                      Receive digest summaries for flagged identity events
                    </p>
                  </div>
                  <input
                    type="checkbox"
                    checked={settings.emailAlertsEnabled}
                    onChange={(e) =>
                      setSettings({ ...settings, emailAlertsEnabled: e.target.checked })
                    }
                    className="h-4 w-4 accent-[#315B48]"
                  />
                </label>

                <label className="flex items-center justify-between gap-4 cursor-pointer">
                  <div>
                    <p className="text-[13.5px] font-medium text-[#20221F]">
                      Immediate alert on threshold crossing
                    </p>
                    <p className="text-[12px] text-[#777A73]">
                      Notify immediately when account_threshold_crossed is true
                    </p>
                  </div>
                  <input
                    type="checkbox"
                    checked={settings.highRiskImmediateAlert}
                    onChange={(e) =>
                      setSettings({ ...settings, highRiskImmediateAlert: e.target.checked })
                    }
                    className="h-4 w-4 accent-[#315B48]"
                  />
                </label>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 pt-3 border-t border-[#E6E6E0]">
                <div>
                  <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                    Digest frequency
                  </label>
                  <select
                    value={settings.digestFrequency}
                    onChange={(e) =>
                      setSettings({
                        ...settings,
                        digestFrequency: e.target.value as SecuritySettings['digestFrequency'],
                      })
                    }
                    className="w-full h-9 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] text-[13px]"
                  >
                    <option value="REALTIME">Real-time</option>
                    <option value="DAILY">Daily summary</option>
                    <option value="WEEKLY">Weekly summary</option>
                  </select>
                </div>

                <div>
                  <label className="block text-[12.5px] font-medium text-[#20221F] mb-1">
                    Configured ML account threshold
                  </label>
                  <input
                    type="text"
                    readOnly
                    value={
                      settings.configuredRiskThreshold !== null
                        ? formatThreshold(settings.configuredRiskThreshold)
                        : 'Managed by ML bundle'
                    }
                    className="w-full h-9 px-3 rounded-[8px] border border-[#E6E6E0] bg-[#F7F7F4] font-mono text-[13px] text-[#5B5E57]"
                  />
                </div>
              </div>

              <div className="pt-3 border-t border-[#E6E6E0] flex flex-wrap items-center justify-between gap-3">
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  onClick={() => setConfirmSignOutAll(true)}
                  className="text-[#8B3A32] hover:bg-[#F6ECEA]"
                >
                  <LogOut className="h-3.5 w-3.5" strokeWidth={1.5} />
                  Sign out all sessions
                </Button>

                <Button type="submit" variant="primary" disabled={saving}>
                  <Save className="h-3.5 w-3.5" strokeWidth={1.5} />
                  {saving ? 'Saving...' : 'Save changes'}
                </Button>
              </div>
            </form>
          </Panel>
        )
      )}

      <Modal
        open={confirmSignOutAll}
        onClose={() => setConfirmSignOutAll(false)}
        title="Sign out all active sessions"
        description="Revoke all active Java authentication tokens across devices."
      >
        <p className="text-[13.5px] text-[#5B5E57] leading-relaxed mb-5">
          Every signed-in browser and API session will be invalidated immediately and you will need to re-authenticate.
        </p>
        <div className="flex justify-end gap-2.5">
          <Button variant="secondary" onClick={() => setConfirmSignOutAll(false)}>
            Cancel
          </Button>
          <Button variant="danger" onClick={() => void handleLogoutAll()}>
            Terminate all sessions
          </Button>
        </div>
      </Modal>

      {user?.role === 'ADMIN' && (
        <Panel padding="none" className="overflow-hidden">
          <div className="px-6 py-4 border-b border-[#E6E6E0]">
            <h3 className="text-[15px] font-medium text-[#20221F]">
              Administrator user management
            </h3>
            <p className="text-[12.5px] text-[#777A73] mt-0.5">
              Manage registered operator roles and account status in H2
            </p>
          </div>
          <div className="divide-y divide-[#E6E6E0]">
            {adminUsers.map((u) => (
              <div
                key={u.id}
                className="px-6 py-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
              >
                <div>
                  <p className="text-[13.5px] font-medium text-[#20221F]">{u.fullName}</p>
                  <p className="text-[12px] font-mono text-[#777A73]">
                    {u.email} · {u.id}
                  </p>
                </div>
                <div className="flex items-center gap-2">
                  <select
                    aria-label={`Role for ${u.email}`}
                    value={u.role}
                    onChange={(e) => void handleAdminUserUpdate(u.id, { role: e.target.value })}
                    className="h-8 px-2.5 rounded-[6px] border border-[#E6E6E0] bg-[#FFFFFF] text-[12.5px]"
                  >
                    <option value="USER">USER</option>
                    <option value="ADMIN">ADMIN</option>
                  </select>
                  <select
                    aria-label={`Status for ${u.email}`}
                    value={u.status || 'ACTIVE'}
                    onChange={(e) => void handleAdminUserUpdate(u.id, { status: e.target.value })}
                    className="h-8 px-2.5 rounded-[6px] border border-[#E6E6E0] bg-[#FFFFFF] text-[12.5px]"
                  >
                    <option value="ACTIVE">ACTIVE</option>
                    <option value="DISABLED">DISABLED</option>
                  </select>
                </div>
              </div>
            ))}
          </div>
        </Panel>
      )}
    </div>
  );
}
