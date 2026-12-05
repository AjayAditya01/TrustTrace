import { useEffect, useState, type ReactNode } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { AnimatePresence, motion } from 'framer-motion';
import {
  Activity,
  AlertTriangle,
  Bell,
  ChevronRight,
  Eye,
  FlaskConical,
  Laptop,
  LayoutGrid,
  LogOut,
  Menu,
  Search,
  Settings,
  ShieldAlert,
  X,
} from 'lucide-react';
import { Logo } from '@/components/ui/Logo';
import { useAuth } from '@/context/AuthContext';
import { trustTraceApi } from '@/services/trustTraceApi';
import type { SecurityAlert } from '@/types/api';
import { formatShortDate } from '@/lib/formatters';
import { RiskIndicator, SimulatedBadge } from '@/components/ui/RiskIndicator';

interface NavItem {
  label: string;
  to: string;
  icon: typeof LayoutGrid;
  searchable?: boolean;
}

const NAV_ITEMS: NavItem[] = [
  { label: 'Overview', to: '/app/overview', icon: LayoutGrid },
  { label: 'Identity Monitoring', to: '/app/monitoring', icon: Eye, searchable: true },
  { label: 'Threat Detection', to: '/app/threats', icon: ShieldAlert },
  { label: 'Activity', to: '/app/activity', icon: Activity },
  { label: 'Incidents', to: '/app/incidents', icon: AlertTriangle, searchable: true },
  { label: 'Simulation Lab', to: '/app/simulation', icon: FlaskConical },
  { label: 'Devices', to: '/app/devices', icon: Laptop },
  { label: 'Settings', to: '/app/settings', icon: Settings },
];

export interface AppShellOutletContext {
  globalSearch: string;
  setGlobalSearch: (v: string) => void;
  refreshAlerts: () => void;
}

export function AppShell() {
  const { user, isOfflinePreview, logout } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();

  const [mobileNavOpen, setMobileNavOpen] = useState(false);
  const [alertsOpen, setAlertsOpen] = useState(false);
  const [profileOpen, setProfileOpen] = useState(false);
  const [alerts, setAlerts] = useState<SecurityAlert[] | null>(null);
  const [alertsError, setAlertsError] = useState<string | null>(null);
  const [globalSearch, setGlobalSearch] = useState('');

  const activeItem =
    NAV_ITEMS.find((item) => location.pathname.startsWith(item.to)) ?? NAV_ITEMS[0];

  useEffect(() => {
    setMobileNavOpen(false);
    setAlertsOpen(false);
    setProfileOpen(false);
    setGlobalSearch('');
  }, [location.pathname]);

  const loadAlerts = async () => {
    if (isOfflinePreview) return;
    setAlertsError(null);
    try {
      const data = await trustTraceApi.getAlerts();
      setAlerts(data);
    } catch (err) {
      setAlerts(null);
      setAlertsError(err instanceof Error ? err.message : 'Unable to fetch alerts');
    }
  };

  useEffect(() => {
    if (!isOfflinePreview) {
      void loadAlerts();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [location.pathname, isOfflinePreview]);

  useEffect(() => {
    if (alertsOpen && !isOfflinePreview) {
      void loadAlerts();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [alertsOpen]);

  const unacknowledgedCount = alerts ? alerts.filter((a) => !a.acknowledged).length : 0;

  const handleSignOut = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  const renderSidebarContent = (isMobile = false): ReactNode => (
    <div className="flex flex-col h-full bg-[#20231F] text-[#F7F7F4]">
      <div className="h-16 px-5 flex items-center justify-between border-b border-white/[0.08]">
        <Link to="/" className="focus-visible:outline-none">
          <Logo variant="light" />
        </Link>
        {isMobile && (
          <button
            type="button"
            onClick={() => setMobileNavOpen(false)}
            aria-label="Close navigation"
            className="h-8 w-8 rounded-[8px] flex items-center justify-center text-[#A1A69C] hover:text-[#F7F7F4] hover:bg-white/[0.06]"
          >
            <X className="h-4 w-4" strokeWidth={1.5} />
          </button>
        )}
      </div>

      <nav className="flex-1 px-3 py-5 space-y-1 overflow-y-auto" aria-label="Primary sidebar">
        {NAV_ITEMS.map((item) => {
          const Icon = item.icon;
          const isActive = location.pathname.startsWith(item.to);
          return (
            <NavLink
              key={item.to}
              to={item.to}
              className="relative flex items-center gap-3 h-9 px-3 rounded-[8px] text-[13.5px] transition-colors duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#8A947A]/60"
            >
              {isActive && (
                <motion.span
                  layoutId={isMobile ? 'sidebar-active-mobile' : 'sidebar-active-desktop'}
                  transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
                  className="absolute inset-0 rounded-[8px] bg-[#2C312B] border border-white/[0.08]"
                />
              )}
              <Icon
                className={`relative z-10 h-4 w-4 shrink-0 ${
                  isActive ? 'text-[#F7F7F4]' : 'text-[#A1A69C]'
                }`}
                strokeWidth={1.5}
              />
              <span
                className={`relative z-10 truncate ${
                  isActive ? 'text-[#F7F7F4] font-medium' : 'text-[#C6C9C1]'
                }`}
              >
                {item.label}
              </span>
            </NavLink>
          );
        })}
      </nav>

      <div className="p-4 border-t border-white/[0.08]">
        <div className="rounded-[10px] bg-[#272B26] border border-white/[0.06] px-3.5 py-3">
          <p className="text-[11.5px] font-mono text-[#8A947A]">Architecture</p>
          <p className="text-[12.5px] text-[#E4E5E0] mt-1">
            Java Spring Boot → ML v3.1.0
          </p>
        </div>
      </div>
    </div>
  );

  return (
    <div className="min-h-screen bg-[#F7F7F4] text-[#20221F] flex">
      {/* Desktop Sidebar */}
      <aside className="hidden lg:block w-[248px] shrink-0 border-r border-[#E6E6E0] sticky top-0 h-screen">
        {renderSidebarContent(false)}
      </aside>

      {/* Mobile Drawer */}
      <AnimatePresence>
        {mobileNavOpen && (
          <div className="fixed inset-0 z-50 lg:hidden flex">
            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.18 }}
              onClick={() => setMobileNavOpen(false)}
              className="fixed inset-0 bg-[#20221F]/40"
            />
            <motion.aside
              initial={{ x: '-100%' }}
              animate={{ x: 0 }}
              exit={{ x: '-100%' }}
              transition={{ duration: 0.24, ease: [0.22, 1, 0.36, 1] }}
              className="relative z-10 w-[264px] h-full"
            >
              {renderSidebarContent(true)}
            </motion.aside>
          </div>
        )}
      </AnimatePresence>

      {/* Main Column */}
      <div className="flex-1 min-w-0 flex flex-col">
        {/* Offline / Disconnected Backend Bar */}
        {isOfflinePreview && (
          <div className="bg-[#F6F1E7] border-b border-[#E6E6E0] px-4 sm:px-8 py-2 flex flex-wrap items-center justify-between gap-2 text-[12.5px] text-[#7A6139]">
            <span>
              Offline shell inspection mode — Java Spring Boot backend is not connected. Real empty and error states are shown with zero fabricated metrics.
            </span>
            <Link to="/login" className="font-medium underline underline-offset-2 text-[#20221F]">
              Connect via Sign in
            </Link>
          </div>
        )}

        {/* Top Bar */}
        <header className="h-16 bg-[#FFFFFF] border-b border-[#E6E6E0] px-4 sm:px-8 flex items-center justify-between gap-4 sticky top-0 z-30">
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              onClick={() => setMobileNavOpen(true)}
              aria-label="Open navigation"
              className="lg:hidden h-9 w-9 rounded-[8px] border border-[#E6E6E0] flex items-center justify-center text-[#20221F] hover:bg-[#F0F0EC]"
            >
              <Menu className="h-4 w-4" strokeWidth={1.5} />
            </button>

            <div className="min-w-0">
              <div className="hidden sm:flex items-center gap-1.5 text-[12px] text-[#777A73]">
                <span>TrustTrace</span>
                <ChevronRight className="h-3 w-3" strokeWidth={1.5} />
                <span>{activeItem.label}</span>
              </div>
              <h1 className="text-[16px] sm:text-[17px] font-medium text-[#20221F] truncate">
                {activeItem.label}
              </h1>
            </div>
          </div>

          <div className="flex items-center gap-2.5 sm:gap-3">
            {activeItem.searchable && (
              <div className="relative hidden md:block w-[220px]">
                <Search
                  className="h-3.5 w-3.5 text-[#777A73] absolute left-3 top-1/2 -translate-y-1/2"
                  strokeWidth={1.5}
                />
                <input
                  type="search"
                  value={globalSearch}
                  onChange={(e) => setGlobalSearch(e.target.value)}
                  placeholder="Quick filter..."
                  aria-label="Quick filter"
                  className="w-full h-8 pl-8 pr-3 rounded-[8px] border border-[#E6E6E0] bg-[#F7F7F4] text-[13px] text-[#20221F] placeholder:text-[#9A9D96] focus:outline-none focus:bg-[#FFFFFF] focus:border-[#315B48]"
                />
              </div>
            )}

            {/* Notifications */}
            <div className="relative">
              <button
                type="button"
                onClick={() => {
                  setAlertsOpen((v) => !v);
                  setProfileOpen(false);
                }}
                aria-label="Notifications"
                className="relative h-9 w-9 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] hover:bg-[#F0F0EC] flex items-center justify-center text-[#5B5E57] transition-colors cursor-pointer"
              >
                <Bell className="h-4 w-4" strokeWidth={1.5} />
                {unacknowledgedCount > 0 && (
                  <span className="absolute top-1.5 right-1.5 h-1.5 w-1.5 rounded-full bg-[#9E473E]" />
                )}
              </button>

              <AnimatePresence>
                {alertsOpen && (
                  <motion.div
                    initial={{ opacity: 0, y: 6 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={{ opacity: 0, y: 6 }}
                    transition={{ duration: 0.18, ease: [0.22, 1, 0.36, 1] }}
                    className="absolute right-0 mt-2 w-[340px] bg-[#FFFFFF] border border-[#E6E6E0] rounded-[12px] shadow-[0_14px_32px_rgba(32,34,31,0.1)] overflow-hidden z-40"
                  >
                    <div className="px-4 py-3 border-b border-[#E6E6E0] flex items-center justify-between">
                      <span className="text-[13px] font-medium text-[#20221F]">
                        Security notifications
                      </span>
                      <button
                        type="button"
                        onClick={() => void loadAlerts()}
                        className="text-[12px] text-[#315B48] hover:underline cursor-pointer"
                      >
                        Refresh
                      </button>
                    </div>
                    <div className="max-h-[300px] overflow-y-auto">
                      {alertsError ? (
                        <div className="p-4 text-[12.5px] text-[#777A73]">
                          {alertsError}
                        </div>
                      ) : alerts === null ? (
                        <div className="p-4 text-[12.5px] text-[#777A73]">
                          Loading alerts from Java backend...
                        </div>
                      ) : alerts.length === 0 ? (
                        <div className="p-5 text-center text-[13px] text-[#777A73]">
                          No active security notifications.
                        </div>
                      ) : (
                        <div className="divide-y divide-[#E6E6E0]">
                          {alerts.slice(0, 6).map((alert) => (
                            <div key={alert.alertId} className="p-3.5 hover:bg-[#F7F7F4]">
                              <div className="flex items-center justify-between gap-2 mb-1">
                                <div className="flex items-center gap-1.5">
                                  <RiskIndicator level={alert.severity} subtle />
                                  {alert.simulated && <SimulatedBadge />}
                                </div>
                                <span className="text-[11px] font-mono text-[#777A73]">
                                  {formatShortDate(alert.createdAt)}
                                </span>
                              </div>
                              <p className="text-[13px] font-medium text-[#20221F]">{alert.title}</p>
                              <p className="text-[12px] text-[#777A73] mt-0.5 line-clamp-2">
                                {alert.description}
                              </p>
                            </div>
                          ))}
                        </div>
                      )}
                    </div>
                    <div className="px-4 py-2.5 border-t border-[#E6E6E0] bg-[#FAF9F6] flex items-center justify-between">
                      <Link
                        to="/app/incidents"
                        onClick={() => setAlertsOpen(false)}
                        className="text-[12px] font-medium text-[#315B48] hover:underline"
                      >
                        Open Incident Center
                      </Link>
                      {alerts && alerts.length > 6 && (
                        <span className="text-[11px] font-mono text-[#777A73]">
                          +{alerts.length - 6} more
                        </span>
                      )}
                    </div>
                  </motion.div>
                )}
              </AnimatePresence>
            </div>

            {/* User Profile */}
            <div className="relative">
              <button
                type="button"
                onClick={() => {
                  setProfileOpen((v) => !v);
                  setAlertsOpen(false);
                }}
                className="h-9 pl-2.5 pr-3 rounded-[8px] border border-[#E6E6E0] bg-[#FFFFFF] hover:bg-[#F0F0EC] flex items-center gap-2.5 transition-colors cursor-pointer"
              >
                <span className="h-6 w-6 rounded-[6px] bg-[#20231F] text-[#F7F7F4] text-[11px] font-medium flex items-center justify-center">
                  {user?.fullName ? user.fullName.slice(0, 2).toUpperCase() : 'OP'}
                </span>
                <span className="hidden sm:inline text-[13px] font-medium text-[#20221F] max-w-[120px] truncate">
                  {user?.fullName || 'Operator'}
                </span>
              </button>

              <AnimatePresence>
                {profileOpen && (
                  <motion.div
                    initial={{ opacity: 0, y: 6 }}
                    animate={{ opacity: 1, y: 0 }}
                    exit={{ opacity: 0, y: 6 }}
                    transition={{ duration: 0.18, ease: [0.22, 1, 0.36, 1] }}
                    className="absolute right-0 mt-2 w-[240px] bg-[#FFFFFF] border border-[#E6E6E0] rounded-[12px] shadow-[0_14px_32px_rgba(32,34,31,0.1)] overflow-hidden z-40"
                  >
                    <div className="px-4 py-3 border-b border-[#E6E6E0]">
                      <p className="text-[13.5px] font-medium text-[#20221F] truncate">
                        {user?.fullName || 'Unauthenticated Preview'}
                      </p>
                      <p className="text-[12px] text-[#777A73] truncate mt-0.5">
                        {user?.email || 'Java session disconnected'}
                      </p>
                      {user?.role && (
                        <p className="text-[11px] font-mono text-[#315B48] mt-1">
                          {user.role}
                        </p>
                      )}
                    </div>
                    <div className="p-1.5">
                      <Link
                        to="/app/settings"
                        className="flex items-center gap-2 px-3 py-2 rounded-[8px] text-[13px] text-[#20221F] hover:bg-[#F0F0EC]"
                      >
                        <Settings className="h-3.5 w-3.5 text-[#777A73]" strokeWidth={1.5} />
                        Settings
                      </Link>
                      <button
                        type="button"
                        onClick={() => void handleSignOut()}
                        className="w-full flex items-center gap-2 px-3 py-2 rounded-[8px] text-[13px] text-[#8B3A32] hover:bg-[#F6ECEA] cursor-pointer"
                      >
                        <LogOut className="h-3.5 w-3.5" strokeWidth={1.5} />
                        Sign out
                      </button>
                    </div>
                  </motion.div>
                )}
              </AnimatePresence>
            </div>
          </div>
        </header>

        {/* Main Workspace Content */}
        <main className="flex-1 w-full max-w-[1440px] mx-auto px-4 sm:px-8 py-7">
          <motion.div
            key={location.pathname}
            initial={{ opacity: 0, y: 6 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
          >
            <Outlet context={{ globalSearch, setGlobalSearch, refreshAlerts: () => void loadAlerts() } satisfies AppShellOutletContext} />
          </motion.div>
        </main>
      </div>
    </div>
  );
}
