import { useCallback, useEffect, useState } from 'react';
import { Laptop, RefreshCw, ShieldCheck, Trash2 } from 'lucide-react';
import { Panel } from '@/components/ui/Panel';
import { Button } from '@/components/ui/Button';
import { EmptyState } from '@/components/ui/EmptyState';
import { ApiUnavailableBanner } from '@/components/ui/ApiUnavailableBanner';
import { Modal } from '@/components/ui/Modal';
import { Skeleton } from '@/components/ui/Skeleton';
import { useToast } from '@/components/ui/ToastProvider';
import { trustTraceApi } from '@/services/trustTraceApi';
import type { TrustedDevice } from '@/types/api';
import { formatDateTime, formatScore } from '@/lib/formatters';

export function DevicesPage() {
  const { pushToast } = useToast();

  const [devices, setDevices] = useState<TrustedDevice[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [deviceToRevoke, setDeviceToRevoke] = useState<TrustedDevice | null>(null);
  const [mutating, setMutating] = useState(false);

  const loadDevices = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await trustTraceApi.getDevices();
      setDevices(data);
    } catch (err) {
      setDevices([]);
      setError(err instanceof Error ? err.message : 'Unable to fetch devices');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadDevices();
  }, [loadDevices]);

  const handleToggleTrust = async (device: TrustedDevice) => {
    setMutating(true);
    try {
      const updated = await trustTraceApi.updateDeviceTrust(device.deviceId, !device.trusted);
      setDevices((prev) =>
        prev.map((d) => (d.deviceId === updated.deviceId ? updated : d))
      );
      pushToast({
        title: updated.trusted ? 'Device marked trusted' : 'Device trust removed',
        description: updated.deviceName,
        tone: 'success',
      });
    } catch (err) {
      pushToast({
        title: 'Unable to update device trust',
        description: err instanceof Error ? err.message : 'Java endpoint unavailable',
        tone: 'error',
      });
    } finally {
      setMutating(false);
    }
  };

  const handleConfirmRevoke = async () => {
    if (!deviceToRevoke) return;
    setMutating(true);
    try {
      await trustTraceApi.revokeDevice(deviceToRevoke.deviceId);
      setDevices((prev) => prev.filter((d) => d.deviceId !== deviceToRevoke.deviceId));
      pushToast({
        title: 'Device revoked',
        description: `${deviceToRevoke.deviceName} has been removed from active devices.`,
        tone: 'neutral',
      });
      setDeviceToRevoke(null);
    } catch (err) {
      pushToast({
        title: 'Unable to revoke device',
        description: err instanceof Error ? err.message : 'Java endpoint unavailable',
        tone: 'error',
      });
    } finally {
      setMutating(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <p className="text-[12.5px] text-[#777A73]">Recognized endpoints &amp; trust posture</p>
          <h2 className="text-[22px] font-medium tracking-[-0.02em] text-[#20221F] mt-0.5">
            Devices
          </h2>
        </div>
        <Button variant="secondary" size="sm" onClick={() => void loadDevices()} disabled={loading}>
          <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} strokeWidth={1.5} />
          Refresh
        </Button>
      </div>

      {error && !loading && (
        <ApiUnavailableBanner
          endpoint="/api/devices"
          message={error}
          onRetry={() => void loadDevices()}
        />
      )}

      <Panel padding="none" className="overflow-hidden">
        {loading ? (
          <div className="p-6 space-y-3">
            <Skeleton className="h-14 w-full" />
            <Skeleton className="h-14 w-full" />
            <Skeleton className="h-14 w-full" />
          </div>
        ) : devices.length > 0 ? (
          <div className="divide-y divide-[#E6E6E0]">
            {devices.map((device) => (
              <div
                key={device.deviceId}
                className="px-6 py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4"
              >
                <div className="flex items-start gap-3.5">
                  <div className="h-9 w-9 rounded-[8px] border border-[#E6E6E0] bg-[#F7F7F4] flex items-center justify-center text-[#5B5E57] shrink-0 mt-0.5">
                    <Laptop className="h-4 w-4" strokeWidth={1.5} />
                  </div>
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <p className="text-[14px] font-medium text-[#20221F]">{device.deviceName}</p>
                      {device.currentSession && (
                        <span className="text-[11.5px] font-mono px-2 py-0.5 rounded bg-[#EEF3F0] text-[#2A523F]">
                          Current session
                        </span>
                      )}
                    </div>
                    <p className="text-[12.5px] text-[#777A73] mt-0.5">
                      {device.platform}
                      {device.browser ? ` · ${device.browser}` : ''} ·{' '}
                      {device.location || 'Location unavailable'}
                    </p>
                    <p className="text-[12px] font-mono text-[#777A73] mt-1">
                      Trust score {formatScore(device.trustScore, 2)} · Last seen{' '}
                      {formatDateTime(device.lastSeenAt)}
                    </p>
                  </div>
                </div>

                <div className="flex items-center gap-2 shrink-0">
                  <Button
                    variant="secondary"
                    size="sm"
                    disabled={mutating}
                    onClick={() => void handleToggleTrust(device)}
                  >
                    <ShieldCheck className="h-3.5 w-3.5 text-[#315B48]" strokeWidth={1.5} />
                    {device.trusted ? 'Trusted' : 'Mark trusted'}
                  </Button>
                  <Button
                    variant="ghost"
                    size="sm"
                    disabled={mutating}
                    onClick={() => setDeviceToRevoke(device)}
                    className="text-[#8B3A32] hover:bg-[#F6ECEA]"
                  >
                    <Trash2 className="h-3.5 w-3.5" strokeWidth={1.5} />
                    Revoke
                  </Button>
                </div>
              </div>
            ))}
          </div>
        ) : (
          <EmptyState
            icon={Laptop}
            title="No devices registered"
            description="Observed endpoints and trusted device fingerprints managed by the Java backend will appear here."
          />
        )}
      </Panel>

      <Modal
        open={deviceToRevoke !== null}
        onClose={() => setDeviceToRevoke(null)}
        title="Revoke device access"
        description="Confirm removal of this device from trusted identity sessions."
      >
        {deviceToRevoke && (
          <div className="space-y-5">
            <p className="text-[13.5px] text-[#5B5E57] leading-relaxed">
              Revoking <span className="font-medium text-[#20221F]">{deviceToRevoke.deviceName}</span>{' '}
              will terminate associated tokens and flag future logins from this fingerprint as a new device.
            </p>
            <div className="flex justify-end gap-2.5">
              <Button variant="secondary" onClick={() => setDeviceToRevoke(null)}>
                Cancel
              </Button>
              <Button variant="danger" disabled={mutating} onClick={() => void handleConfirmRevoke()}>
                {mutating ? 'Revoking...' : 'Revoke device'}
              </Button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
