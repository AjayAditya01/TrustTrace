import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { MotionConfig } from 'framer-motion';
import { AuthProvider } from '@/context/AuthContext';
import { ToastProvider } from '@/components/ui/ToastProvider';
import { ProtectedRoute } from '@/components/auth/ProtectedRoute';
import { AppShell } from '@/components/layout/AppShell';
import { LandingPage } from '@/pages/LandingPage';
import { LoginPage } from '@/pages/LoginPage';
import { RegisterPage } from '@/pages/RegisterPage';
import { OverviewPage } from '@/pages/app/OverviewPage';
import { IdentityMonitoringPage } from '@/pages/app/IdentityMonitoringPage';
import { ThreatDetectionPage } from '@/pages/app/ThreatDetectionPage';
import { ActivityPage } from '@/pages/app/ActivityPage';
import { IncidentsPage } from '@/pages/app/IncidentsPage';
import { SimulationLabPage } from '@/pages/app/SimulationLabPage';
import { DevicesPage } from '@/pages/app/DevicesPage';
import { SettingsPage } from '@/pages/app/SettingsPage';

export function App() {
  return (
    <MotionConfig reducedMotion="user">
      <ToastProvider>
        <AuthProvider>
          <BrowserRouter>
            <Routes>
              <Route path="/" element={<LandingPage />} />
              <Route path="/login" element={<LoginPage />} />
              <Route path="/register" element={<RegisterPage />} />

              <Route
                path="/app"
                element={
                  <ProtectedRoute>
                    <AppShell />
                  </ProtectedRoute>
                }
              >
                <Route index element={<Navigate to="/app/overview" replace />} />
                <Route path="overview" element={<OverviewPage />} />
                <Route path="monitoring" element={<IdentityMonitoringPage />} />
                <Route path="threats" element={<ThreatDetectionPage />} />
                <Route path="activity" element={<ActivityPage />} />
                <Route path="incidents" element={<IncidentsPage />} />
                <Route path="simulation" element={<SimulationLabPage />} />
                <Route path="devices" element={<DevicesPage />} />
                <Route path="settings" element={<SettingsPage />} />
              </Route>

              <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </BrowserRouter>
        </AuthProvider>
      </ToastProvider>
    </MotionConfig>
  );
}

export default App;
