import { apiRequest } from './apiClient';
import type {
  ActivityAnalytics,
  AuthSessionResponse,
  BackendHealthStatus,
  DashboardSummary,
  EventIngestResult,
  IdentityEventRecord,
  IncidentRecord,
  IncidentStatus,
  IngestEventPayload,
  PaginatedResponse,
  SecurityAlert,
  SecuritySettings,
  SimulationHistoryItem,
  SimulationRequest,
  ThreatAssessment,
  TrustedDevice,
  UserProfile,
} from '@/types/api';

const DEVICE_ID_STORAGE_KEY = 'trusttrace_device_id';

function getBrowserDeviceContext() {
  if (typeof window === 'undefined') {
    return {};
  }

  let deviceId: string | undefined;
  try {
    const existing = window.localStorage.getItem(DEVICE_ID_STORAGE_KEY);
    if (existing) {
      deviceId = existing;
    } else {
      const randomPart =
        typeof window.crypto?.randomUUID === 'function'
          ? window.crypto.randomUUID().replace(/-/g, '').slice(0, 12).toUpperCase()
          : `${Date.now().toString(36)}${Math.random().toString(36).slice(2, 8)}`.toUpperCase();
      deviceId = `DEV-${randomPart}`;
      window.localStorage.setItem(DEVICE_ID_STORAGE_KEY, deviceId);
    }
  } catch {
    deviceId = undefined;
  }

  const ua = window.navigator?.userAgent ?? '';
  const browser = ua.includes('Edg/')
    ? 'Edge'
    : ua.includes('Chrome/')
    ? 'Chrome'
    : ua.includes('Firefox/')
    ? 'Firefox'
    : ua.includes('Safari/')
    ? 'Safari'
    : undefined;
  const operatingSystem = ua.includes('Windows')
    ? 'Windows'
    : ua.includes('Mac OS X') || ua.includes('Macintosh')
    ? 'macOS'
    : ua.includes('Android')
    ? 'Android'
    : ua.includes('iPhone') || ua.includes('iPad')
    ? 'iOS'
    : ua.includes('Linux')
    ? 'Linux'
    : undefined;
  const deviceName =
    browser && operatingSystem ? `${browser} on ${operatingSystem}` : browser || operatingSystem;
  const loginAttemptId =
    typeof window.crypto?.randomUUID === 'function'
      ? window.crypto.randomUUID()
      : `${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;

  return { deviceId, deviceName, browser, operatingSystem, loginAttemptId };
}

/**
 * TrustTrace Java Spring Boot REST API adapter.
 * Every endpoint targets Java Spring Boot (/api/*).
 * The browser never communicates directly with the Python ML service.
 */
export const trustTraceApi = {
  // Authentication & Session
  login(credentials: { email: string; password: string }) {
    return apiRequest<AuthSessionResponse>('/auth/login', {
      method: 'POST',
      body: {
        ...credentials,
        ...getBrowserDeviceContext(),
      },
      skipAuthRedirect: true,
    });
  },

  verifyMfa(payload: { challengeId: string; code: string }) {
    return apiRequest<AuthSessionResponse>('/auth/mfa/verify', {
      method: 'POST',
      body: {
        ...payload,
        ...getBrowserDeviceContext(),
      },
      skipAuthRedirect: true,
    });
  },

  register(payload: { fullName: string; email: string; password: string; organization?: string }) {
    return apiRequest<AuthSessionResponse>('/auth/register', {
      method: 'POST',
      body: payload,
      skipAuthRedirect: true,
    });
  },

  getCurrentSession() {
    return apiRequest<UserProfile>('/auth/me', {
      method: 'GET',
      skipAuthRedirect: true,
    });
  },

  logout() {
    return apiRequest<void>('/auth/logout', {
      method: 'POST',
      skipAuthRedirect: true,
    });
  },

  logoutAllSessions() {
    return apiRequest<void>('/auth/logout-all', {
      method: 'POST',
    });
  },

  // Health & Connectivity
  getSystemHealth() {
    return apiRequest<BackendHealthStatus>('/system/health', {
      method: 'GET',
      skipAuthRedirect: true,
    });
  },

  // Overview Dashboard
  getDashboardSummary() {
    return apiRequest<DashboardSummary>('/dashboard/summary', {
      method: 'GET',
    });
  },

  // Notifications / Alerts
  getAlerts(params?: { simulated?: boolean }) {
    const qs =
      params?.simulated !== undefined ? `?simulated=${String(params.simulated)}` : '';
    return apiRequest<SecurityAlert[]>(`/alerts${qs}`, {
      method: 'GET',
    });
  },

  getSimulationAlerts() {
    return apiRequest<SecurityAlert[]>('/simulations/alerts', {
      method: 'GET',
    });
  },

  acknowledgeAlert(alertId: string) {
    return apiRequest<SecurityAlert>(`/alerts/${encodeURIComponent(alertId)}/acknowledge`, {
      method: 'POST',
    });
  },

  // Identity Monitoring & Live Ingestion
  ingestEvent(payload: IngestEventPayload) {
    return apiRequest<EventIngestResult>('/events', {
      method: 'POST',
      body: payload,
    });
  },

  retryEventPrediction(eventId: string) {
    return apiRequest<EventIngestResult>(`/events/${encodeURIComponent(eventId)}/retry-prediction`, {
      method: 'POST',
    });
  },

  getIdentityEvents(params: {
    search?: string;
    eventType?: string;
    riskStatus?: string;
    fromDate?: string;
    toDate?: string;
    includeSimulated?: boolean;
    sortBy?: string;
    sortDir?: 'asc' | 'desc';
    page?: number;
    pageSize?: number;
  }) {
    const query = new URLSearchParams();
    Object.entries(params).forEach(([k, v]) => {
      if (v !== undefined && v !== '' && v !== 'ALL') {
        query.set(k, String(v));
      }
    });
    const qs = query.toString();
    return apiRequest<PaginatedResponse<IdentityEventRecord>>(
      `/identity/events${qs ? `?${qs}` : ''}`,
      { method: 'GET' }
    );
  },

  // Admin User Management
  listUsers() {
    return apiRequest<UserProfile[]>('/users', {
      method: 'GET',
    });
  },

  updateUserRoleStatus(publicId: string, payload: { role?: string; status?: string }) {
    return apiRequest<UserProfile>(`/users/${encodeURIComponent(publicId)}`, {
      method: 'PATCH',
      body: payload,
    });
  },

  getIdentityEventDetail(eventId: string) {
    return apiRequest<IdentityEventRecord>(`/identity/events/${encodeURIComponent(eventId)}`, {
      method: 'GET',
    });
  },

  // Threat Detection (Java fetches persisted ML scoring / triggers Java-mediated inspection)
  getThreatAssessments(accountId?: string) {
    const qs = accountId ? `?accountId=${encodeURIComponent(accountId)}` : '';
    return apiRequest<ThreatAssessment[]>(`/threats/assessments${qs}`, {
      method: 'GET',
    });
  },

  getEventThreatAssessment(eventId: string) {
    return apiRequest<ThreatAssessment>(`/threats/events/${encodeURIComponent(eventId)}`, {
      method: 'GET',
    });
  },

  // Activity Analytics
  getActivityAnalytics(range: '24h' | '7d' | '30d') {
    return apiRequest<ActivityAnalytics>(`/activity/analytics?range=${range}`, {
      method: 'GET',
    });
  },

  // Incident Center
  getIncidents(params?: { status?: string; severity?: string; search?: string }) {
    const query = new URLSearchParams();
    if (params?.status && params.status !== 'ALL') query.set('status', params.status);
    if (params?.severity && params.severity !== 'ALL') query.set('severity', params.severity);
    if (params?.search) query.set('search', params.search);
    const qs = query.toString();
    return apiRequest<IncidentRecord[]>(`/incidents${qs ? `?${qs}` : ''}`, {
      method: 'GET',
    });
  },

  getIncidentDetail(incidentId: string) {
    return apiRequest<IncidentRecord>(`/incidents/${encodeURIComponent(incidentId)}`, {
      method: 'GET',
    });
  },

  updateIncidentStatus(incidentId: string, status: IncidentStatus, notes?: string) {
    return apiRequest<IncidentRecord>(`/incidents/${encodeURIComponent(incidentId)}/status`, {
      method: 'PATCH',
      body: { status, notes },
    });
  },

  // Simulation Lab (Frontend -> Java Spring Boot -> Python ML -> Java -> Frontend)
  runSimulation(payload: SimulationRequest) {
    return apiRequest<ThreatAssessment>('/simulations/run', {
      method: 'POST',
      body: payload,
    });
  },

  getSimulationHistory() {
    return apiRequest<SimulationHistoryItem[]>('/simulations/history', {
      method: 'GET',
    });
  },

  // Devices
  getDevices() {
    return apiRequest<TrustedDevice[]>('/devices', {
      method: 'GET',
    });
  },

  revokeDevice(deviceId: string) {
    return apiRequest<void>(`/devices/${encodeURIComponent(deviceId)}`, {
      method: 'DELETE',
    });
  },

  updateDeviceTrust(deviceId: string, trusted: boolean) {
    return apiRequest<TrustedDevice>(`/devices/${encodeURIComponent(deviceId)}/trust`, {
      method: 'PATCH',
      body: { trusted },
    });
  },

  // Settings
  getSettings() {
    return apiRequest<SecuritySettings>('/settings', {
      method: 'GET',
    });
  },

  updateSettings(payload: Partial<SecuritySettings>) {
    return apiRequest<SecuritySettings>('/settings', {
      method: 'PUT',
      body: payload,
    });
  },
};
