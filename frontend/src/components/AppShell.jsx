import React, { useState, useEffect, useRef } from 'react';
import { useAuth } from '../hooks/useAuth';

const NAV_ITEMS = [
  { id: 'dashboard', label: 'Dashboard', icon: 'space_dashboard' },
  { id: 'discover', label: 'Discover Courses', icon: 'explore' },
  { id: 'my-learning', label: 'My Learning', icon: 'school' },
  { id: 'playlists', label: 'Playlists', icon: 'playlist_play' },
  { id: 'study-planner', label: 'Study Planner', icon: 'calendar_month' },
  { id: 'ai-assistant', label: 'AI Study Assistant', icon: 'auto_awesome' },
  { id: 'profile', label: 'Profile', icon: 'person' },
];

export default function AppShell({
  activeView,
  pageTitle,
  searchPlaceholder = 'Search courses, playlists, or notes...',
  onNavigate,
  onSearch,
  onAuthClick,
  headerLeft,
  headerRight,
  children,
}) {
  const { user, isAuthenticated, logout } = useAuth();
  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  const [headerQuery, setHeaderQuery] = useState('');
  const [showNotifToast, setShowNotifToast] = useState(false);
  const searchInputRef = useRef(null);

  useEffect(() => {
    const handleKeyDown = (e) => {
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        searchInputRef.current?.focus();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, []);

  const handleHeaderSearch = (e) => {
    e.preventDefault();
    const trimmed = headerQuery.trim();
    if (trimmed && onSearch) {
      onSearch(trimmed);
    } else if (onNavigate) {
      onNavigate('discover');
    }
  };

  const handleNavClick = (id) => {
    setMobileOpen(false);
    if (onNavigate) onNavigate(id);
  };

  const userInitial = user?.name ? user.name.charAt(0).toUpperCase() : 'G';
  const userName = isAuthenticated && user?.name ? user.name : 'Guest Learner';
  const userTrack = isAuthenticated
    ? user?.education || user?.college || 'CS & AI Track'
    : 'Sign in to sync progress';

  const renderSidebarContent = (isMobile = false) => {
    const isCollapsed = !isMobile && collapsed;
    return (
      <div className="flex flex-col justify-between h-full">
        <div className="flex flex-col gap-gutter-lg">
          <div className="flex items-center justify-between px-gutter-sm pt-gutter-xs">
            <button
              type="button"
              onClick={() => handleNavClick('dashboard')}
              className="flex items-center gap-gutter-sm text-left"
            >
              <svg width="24" height="24" viewBox="0 0 28 28" fill="none" aria-hidden="true" className="shrink-0">
                <rect width="28" height="28" rx="7" fill="#D7FF64" fillOpacity="0.14" />
                <path
                  d="M8 9.5H20M14 9.5V19.5M10.5 14.5L14 19.5L17.5 14.5"
                  stroke="#D7FF64"
                  strokeWidth="2"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                />
                <circle cx="20" cy="9.5" r="2" fill="#A6C66B" />
              </svg>
              {!isCollapsed && (
                <span className="font-headline text-headline-sm text-on-surface">TrustTrace</span>
              )}
            </button>

            {isMobile ? (
              <button
                type="button"
                aria-label="Close menu"
                onClick={() => setMobileOpen(false)}
                className="inline-flex items-center justify-center w-7 h-7 rounded-sm text-on-surface-variant hover:bg-surface-container hover:text-on-surface transition-colors duration-state-change"
              >
                <span className="material-symbols-outlined text-title-md" aria-hidden="true">close</span>
              </button>
            ) : (
              <button
                type="button"
                aria-label="Toggle sidebar"
                onClick={() => setCollapsed((prev) => !prev)}
                className="inline-flex items-center justify-center w-7 h-7 rounded-sm text-on-surface-variant hover:bg-surface-container hover:text-on-surface transition-colors duration-state-change"
              >
                <span className="material-symbols-outlined text-title-md" aria-hidden="true">dock_to_right</span>
              </button>
            )}
          </div>

          <nav aria-label="Primary navigation" className="flex flex-col gap-gutter-xs">
            {NAV_ITEMS.map((item) => {
              const isActive =
                activeView === item.id ||
                (activeView === 'results' && item.id === 'discover') ||
                (activeView === 'history' && item.id === 'my-learning') ||
                (activeView === 'watch' && item.id === 'my-learning');

              return (
                <button
                  key={item.id}
                  type="button"
                  aria-current={isActive ? 'page' : undefined}
                  onClick={() => handleNavClick(item.id)}
                  title={isCollapsed ? item.label : undefined}
                  className={`flex items-center gap-gutter-sm px-gutter-sm py-gutter-sm rounded font-label text-label-md transition-colors duration-state-change text-left ${
                    isActive
                      ? 'bg-surface-container text-on-surface border border-outline-variant'
                      : 'text-on-surface-variant hover:bg-surface-container/60 hover:text-on-surface border border-transparent'
                  }`}
                >
                  <span
                    className={`material-symbols-outlined text-title-md shrink-0 ${
                      isActive ? 'text-primary material-symbols-filled' : ''
                    }`}
                    aria-hidden="true"
                  >
                    {item.icon}
                  </span>
                  {!isCollapsed && <span className="truncate">{item.label}</span>}
                </button>
              );
            })}
          </nav>
        </div>

        <div className="pt-gutter-md border-t border-outline-variant flex flex-col gap-gutter-sm">
          <div
            onClick={() => (isAuthenticated ? handleNavClick('profile') : onAuthClick?.())}
            role="button"
            tabIndex={0}
            onKeyDown={(e) => {
              if (e.key === 'Enter' || e.key === ' ') {
                if (isAuthenticated) {
                  handleNavClick('profile');
                } else {
                  onAuthClick?.('login');
                }
              }
            }}
            className="flex items-center gap-gutter-sm px-gutter-xs py-gutter-xs rounded hover:bg-surface-container/60 transition-colors duration-state-change cursor-pointer"
          >
            <div className="w-8 h-8 rounded-full bg-surface-container-high border border-outline-variant flex items-center justify-center font-headline text-title-sm text-primary shrink-0">
              {userInitial}
            </div>
            {!isCollapsed && (
              <div className="min-w-0 flex-1">
                <p className="font-title text-title-sm text-on-surface truncate">{userName}</p>
                <p className="font-body text-body-sm text-on-surface-variant truncate">{userTrack}</p>
              </div>
            )}
          </div>

          {!isCollapsed && (
            <div className="px-gutter-xs">
              {isAuthenticated ? (
                <button
                  type="button"
                  onClick={logout}
                  className="w-full flex items-center justify-center gap-gutter-xs py-gutter-xs rounded bg-surface-container border border-outline-variant text-on-surface-variant hover:text-error hover:border-error/40 font-label text-label-sm transition-colors duration-state-change"
                >
                  <span className="material-symbols-outlined text-body-md" aria-hidden="true">logout</span>
                  <span>Sign Out</span>
                </button>
              ) : (
                <button
                  type="button"
                  onClick={() => onAuthClick?.('login')}
                  className="w-full flex items-center justify-center gap-gutter-xs py-gutter-xs rounded bg-primary text-on-primary hover:bg-highlight font-label text-label-sm transition-colors duration-state-change"
                >
                  <span className="material-symbols-outlined text-body-md" aria-hidden="true">login</span>
                  <span>Sign In</span>
                </button>
              )}
            </div>
          )}
        </div>
      </div>
    );
  };

  return (
    <div className="min-h-screen flex bg-surface text-on-surface">
      {/* Desktop Collapsible Sidebar */}
      <aside
        className={`hidden lg:flex flex-col justify-between shrink-0 min-h-screen sticky top-0 h-screen bg-surface-container-low border-r border-outline-variant p-gutter-md transition-[width] duration-sidebar-toggle ease-sidebar-toggle ${
          collapsed ? 'w-20' : 'w-60'
        }`}
      >
        {renderSidebarContent(false)}
      </aside>

      {/* Mobile Drawer Overlay */}
      {mobileOpen && (
        <div
          className="fixed inset-0 z-50 lg:hidden flex bg-surface/70 backdrop-blur-sm"
          onClick={() => setMobileOpen(false)}
        >
          <aside
            className="w-64 max-w-[80vw] h-full bg-surface-container-low border-r border-outline-variant p-gutter-md flex flex-col justify-between"
            onClick={(e) => e.stopPropagation()}
          >
            {renderSidebarContent(true)}
          </aside>
        </div>
      )}

      {/* Main Content Column */}
      <div className="flex-1 min-w-0 flex flex-col">
        <header className="sticky top-0 z-30 h-14 bg-surface/90 backdrop-blur-md border-b border-outline-variant px-gutter-lg flex items-center justify-between gap-gutter-md">
          <div className="flex items-center gap-gutter-md min-w-0">
            <button
              type="button"
              aria-label="Open menu"
              onClick={() => setMobileOpen(true)}
              className="lg:hidden inline-flex items-center justify-center w-8 h-8 rounded bg-surface-container text-on-surface-variant hover:text-on-surface"
            >
              <span className="material-symbols-outlined text-title-md" aria-hidden="true">menu</span>
            </button>
            {headerLeft ? (
              headerLeft
            ) : (
              <h1 className="font-title text-title-md text-on-surface truncate">{pageTitle}</h1>
            )}
          </div>

          {!headerLeft && (
            <form
              role="search"
              onSubmit={handleHeaderSearch}
              className="hidden md:flex items-center gap-gutter-sm w-full max-w-md bg-surface-container-low border border-outline-variant rounded px-gutter-md py-gutter-xs focus-within:border-outline transition-colors duration-state-change"
            >
              <span className="material-symbols-outlined text-title-md text-on-surface-variant" aria-hidden="true">
                search
              </span>
              <input
                ref={searchInputRef}
                type="search"
                aria-label={searchPlaceholder}
                placeholder={searchPlaceholder}
                value={headerQuery}
                onChange={(e) => setHeaderQuery(e.target.value)}
                className="w-full bg-transparent border-none p-0 text-body-sm text-on-surface placeholder:text-on-surface-variant focus:outline-none focus:ring-0"
              />
              <button
                type="submit"
                aria-label="Submit search"
                className="inline-flex items-center justify-center px-gutter-xs py-0.5 rounded-sm bg-surface-container text-on-surface-variant hover:text-on-surface font-mono text-mono-sm transition-colors duration-state-change"
              >
                <span>⌘K</span>
              </button>
            </form>
          )}

          <div className="flex items-center gap-gutter-sm shrink-0 relative">
            {headerRight ? (
              headerRight
            ) : (
              <>
                <button
                  type="button"
                  aria-label="Notifications"
                  onClick={() => {
                    setShowNotifToast((prev) => !prev);
                    setTimeout(() => setShowNotifToast(false), 3000);
                  }}
                  className="inline-flex items-center justify-center w-8 h-8 rounded text-on-surface-variant hover:bg-surface-container hover:text-on-surface transition-colors duration-state-change"
                >
                  <span className="material-symbols-outlined text-title-md" aria-hidden="true">notifications</span>
                </button>
                <button
                  type="button"
                  onClick={() => handleNavClick('ai-assistant')}
                  className="inline-flex items-center justify-center gap-gutter-xs px-gutter-md py-gutter-xs rounded bg-surface-container border border-outline-variant text-on-surface font-label text-label-md hover:bg-surface-container-high transition-colors duration-state-change"
                >
                  <span className="material-symbols-outlined text-body-lg text-primary" aria-hidden="true">
                    auto_awesome
                  </span>
                  <span>Ask AI</span>
                </button>
                {!isAuthenticated && (
                  <button
                    type="button"
                    onClick={() => onAuthClick?.('login')}
                    className="hidden sm:inline-flex items-center justify-center px-gutter-md py-gutter-xs rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight transition-colors duration-state-change"
                  >
                    Sign In
                  </button>
                )}
              </>
            )}

            {showNotifToast && (
              <div className="absolute right-0 top-11 w-64 rounded-md bg-surface-container border border-outline-variant p-gutter-md z-50">
                <p className="font-title text-title-sm text-on-surface">Study telemetry synced</p>
                <p className="font-body text-body-sm text-on-surface-variant pt-gutter-xs">
                  {isAuthenticated
                    ? 'Your playlists, notes, and watch history are up to date.'
                    : 'Sign in to sync playlists, timestamp notes, and watch history.'}
                </p>
              </div>
            )}
          </div>
        </header>

        {children}
      </div>
    </div>
  );
}
