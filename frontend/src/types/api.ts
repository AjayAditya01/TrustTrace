export type RiskLevel = 'LOW' | 'MEDIUM' | 'HIGH';

export type IdentityEventType =
  | 'login'
  | 'password_reset'
  | 'recovery_change'
  | 'profile_change';

export type IncidentStatus =
  | 'OPEN'
  | 'INVESTIGATING'
  | 'ESCALATED'
  | 'RESOLVED'
  | 'FALSE_POSITIVE';

export type IncidentSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export interface UserProfile {
  id: string;
  email: string;
  fullName: string;
  role: string;
  organization?: string;
  status?: 'ACTIVE' | 'DISABLED';
  lastLoginAt?: string;
  createdAt?: string;
}

export interface AuthSessionResponse {
  status?: 'AUTHENTICATED' | 'MFA_REQUIRED';
  token?: string;
  expiresAt?: string;
  user?: UserProfile | null;
  challengeId?: string | null;
  challengeExpiresAt?: string | null;
  recentFailedAttempts?: number | null;
  message?: string | null;
}

export interface DashboardSummary {
  accountSecuritySummary: string;
  lastUpdatedAt: string;
  totalSecurityEvents: number;
  suspiciousEvents: number;
  activeAlerts: number;
  accountRiskStatus: RiskLevel;
  averageAccountRiskScore?: number | null;
  activitySeries: Array<{
    label: string;
    totalEvents: number;
    suspiciousEvents: number;
    failedLogins: number;
  }>;
  recentEvents: IdentityEventRecord[];
  recentAlerts: SecurityAlert[];
}

export interface IdentityEventRecord {
  eventId: string;
  accountId: string;
  accountLabel?: string;
  eventType: IdentityEventType;
  loginSuccessful?: boolean | null;
  deviceId?: string;
  deviceName?: string;
  browser?: string;
  operatingSystem?: string;
  timestamp: string;
  location?: string | null;
  country?: string | null;
  ipAddress?: string | null;
  riskStatus: RiskLevel | null;
  eventModelScore?: number | null;
  accountRiskScore?: number | null;
  mfaSuccess?: boolean;
  isNewDevice?: boolean;
  isNewCountry?: boolean;
  failedLoginAttempts?: number;
  ipRiskScore?: number;
  deviceTrustScore?: number;
  geoVelocityKmh?: number;
  simulated?: boolean;
  scenarioKey?: string | null;
  predictionStatus?: 'PENDING' | 'SCORED' | 'ML_UNAVAILABLE' | 'FAILED';
  predictionError?: string | null;
}

export interface IngestEventPayload {
  accountId?: string;
  eventType: IdentityEventType;
  loginSuccessful?: boolean;
  ipAddress?: string;
  country?: string;
  location?: string;
  deviceId?: string;
  deviceName?: string;
  browser?: string;
  operatingSystem?: string;
  isNewDevice: boolean;
  isNewCountry: boolean;
  failedLoginAttempts: number;
  ipRiskScore: number;
  deviceTrustScore: number;
  geoVelocityKmh: number;
  mfaSuccess: boolean;
}

export interface EventIngestResult {
  event: IdentityEventRecord;
  assessment: ThreatAssessment;
}

export interface PaginatedResponse<T> {
  items: T[];
  total: number;
  page: number;
  pageSize: number;
  totalPages: number;
}

export interface SecurityAlert {
  alertId: string;
  title: string;
  description: string;
  severity: RiskLevel;
  status?: 'NEW' | 'INVESTIGATING' | 'RESOLVED' | 'FALSE_POSITIVE';
  accountId: string;
  eventId?: string;
  investigationNotes?: string | null;
  assignedAdminEmail?: string | null;
  createdAt: string;
  updatedAt?: string;
  acknowledged: boolean;
  simulated?: boolean;
}

export interface HistoricalFeatures {
  failed_attempts_previous_24h: number;
  failed_attempts_previous_72h: number;
  failed_mfa_attempts_24h?: number;
  recovery_changes_previous_7d: number;
  password_resets_previous_7d: number;
  profile_changes_previous_7d: number;
  events_previous_24h: number;
  events_previous_7d: number;
}

export interface ObservedSignals {
  new_device: boolean;
  new_country: boolean;
  mfa_failed: boolean;
  failed_login_attempts: number;
  failed_mfa_attempts_24h?: number;
  ip_risk_score: number;
  device_trust_score: number;
}

export interface ThreatAssessment {
  predictionId?: string;
  accountId: string;
  eventId: string;
  model: string;
  modelVersion: string;
  predictionType: string;
  predictionTimestamp: string;
  eventModelScore: number;
  eventScoreInterpretation: string;
  accountRiskScore: number;
  accountThreshold: number;
  accountThresholdCrossed: boolean;
  riskLevel?: RiskLevel;
  accountAssessmentScope: string;
  historicalFeatures: HistoricalFeatures;
  calculatedFeatures: Record<string, number>;
  observedSignals: ObservedSignals;
  message: string;
  simulated?: boolean;
}

export interface ActivityAnalytics {
  range: '24h' | '7d' | '30d';
  loginActivity: Array<{
    period: string;
    successfulLogins: number;
    failedLogins: number;
  }>;
  eventDistribution: Array<{
    eventType: IdentityEventType;
    count: number;
  }>;
  deviceActivity: Array<{
    deviceName: string;
    platform: string;
    eventCount: number;
    suspiciousCount: number;
    trustScore: number;
  }>;
  timeline: IdentityEventRecord[];
}

export interface IncidentRecord {
  incidentId: string;
  severity: IncidentSeverity;
  accountId: string;
  accountEmail?: string;
  eventCount: number;
  status: IncidentStatus;
  createdAt: string;
  updatedAt?: string;
  summary?: string;
  maxAccountRiskScore?: number | null;
  correlatedEvents?: IdentityEventRecord[];
  notes?: string;
  simulated?: boolean;
}

export interface HistoricalEventInput {
  timestamp: string;
  event_type: IdentityEventType;
  failed_login_attempts: number;
}

export interface SimulationRequest {
  scenarioKey: string;
  accountId: string;
  eventId: string;
  timestamp: string;
  eventType: IdentityEventType;
  isNewDevice: boolean;
  isNewCountry: boolean;
  failedLoginAttempts: number;
  ipRiskScore: number;
  deviceTrustScore: number;
  geoVelocityKmh: number;
  mfaSuccess: boolean;
  lastLoginAt: string | null;
  history: HistoricalEventInput[];
  previousEventScores: number[];
  previousEventModelVersion?: string | null;
}

export interface SimulationHistoryItem {
  simulationId: string;
  scenarioKey: string;
  executedAt: string;
  request: SimulationRequest;
  assessment: ThreatAssessment;
}

export interface TrustedDevice {
  deviceId: string;
  deviceName: string;
  platform: string;
  browser?: string;
  location?: string | null;
  trustScore: number;
  trusted: boolean;
  currentSession?: boolean;
  lastSeenAt: string;
  firstSeenAt?: string;
}

export interface SecuritySettings {
  emailAlertsEnabled: boolean;
  highRiskImmediateAlert: boolean;
  digestFrequency: 'REALTIME' | 'DAILY' | 'WEEKLY';
  configuredRiskThreshold: number | null;
  modelVersion?: string | null;
  sessionTimeoutMinutes: number;
}

export interface BackendHealthStatus {
  javaBackendReachable: boolean;
  mlEngineHealthy?: boolean;
  identityModelVersion?: string;
  checkedAt: string;
  message?: string;
}
