import React, { useState, useEffect, useCallback } from 'react';
import { AuthProvider, useAuth } from './context/AuthContext';
import Dashboard from './pages/Dashboard';
import Discover from './pages/Discover';
import Watch from './pages/Watch';
import MyLearning from './pages/MyLearning';
import StudyPlanner from './pages/StudyPlanner';
import AiAssistant from './pages/AiAssistant';
import Profile from './pages/Profile';
import AddToPlaylistModal from './components/AddToPlaylistModal';
import AuthModal from './components/AuthModal';

const STORAGE_ACTIVE_COURSE = 'trusttrace_active_course';
const STORAGE_SEARCH_QUERY = 'trusttrace_search_query';
const STORAGE_PLANNER_COURSES = 'trusttrace_planner_courses';

function parseLocation() {
  if (typeof window === 'undefined') {
    return { view: 'dashboard', query: '' };
  }
  const path = window.location.pathname.replace(/\/+$/, '') || '/';
  const params = new URLSearchParams(window.location.search);
  const queryParam = params.get('q') || '';

  if (path === '/discover' || path === '/results') {
    return { view: 'discover', query: queryParam };
  }
  if (path.startsWith('/watch')) {
    return { view: 'watch', query: queryParam };
  }
  if (path === '/my-learning') {
    return { view: 'my-learning', query: queryParam };
  }
  if (path === '/playlists') {
    return { view: 'playlists', query: queryParam };
  }
  if (path === '/history') {
    return { view: 'history', query: queryParam };
  }
  if (path === '/study-planner') {
    return { view: 'study-planner', query: queryParam };
  }
  if (path === '/ai-assistant') {
    return { view: 'ai-assistant', query: queryParam };
  }
  if (path === '/profile') {
    return { view: 'profile', query: queryParam };
  }
  return { view: 'dashboard', query: queryParam };
}

function buildUrl(view, { query = '', course = null } = {}) {
  switch (view) {
    case 'discover':
    case 'results':
      return query ? `/discover?q=${encodeURIComponent(query)}` : '/discover';
    case 'watch':
      return course?.videoId ? `/watch/${encodeURIComponent(course.videoId)}` : '/watch';
    case 'my-learning':
      return '/my-learning';
    case 'playlists':
      return '/playlists';
    case 'history':
      return '/history';
    case 'study-planner':
      return '/study-planner';
    case 'ai-assistant':
      return '/ai-assistant';
    case 'profile':
      return '/profile';
    default:
      return '/';
  }
}

function readStoredCourse() {
  try {
    const raw = sessionStorage.getItem(STORAGE_ACTIVE_COURSE);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

function readStoredQuery() {
  try {
    return sessionStorage.getItem(STORAGE_SEARCH_QUERY) || '';
  } catch {
    return '';
  }
}

function readStoredPlannerCourses() {
  try {
    const raw = sessionStorage.getItem(STORAGE_PLANNER_COURSES);
    return raw ? JSON.parse(raw) : [];
  } catch {
    return [];
  }
}

function AppContent() {
  const { isAuthenticated } = useAuth();
  const [initialLoc] = useState(parseLocation);
  const [currentView, setCurrentView] = useState(initialLoc.view);
  const [previousView, setPreviousView] = useState('dashboard');
  const [searchQuery, setSearchQuery] = useState(initialLoc.query || readStoredQuery());
  const [activeCourse, setActiveCourse] = useState(readStoredCourse);
  const [plannerCourses, setPlannerCourses] = useState(readStoredPlannerCourses);
  const [playlistModalCourse, setPlaylistModalCourse] = useState(null);
  const [authModalState, setAuthModalState] = useState({ open: false, tab: 'login' });

  const syncHistory = useCallback((view, options = {}) => {
    if (typeof window === 'undefined') return;
    const targetUrl = buildUrl(view, options);
    const currentUrl = window.location.pathname + window.location.search;
    if (currentUrl !== targetUrl) {
      window.history.pushState({ view }, '', targetUrl);
    }
  }, []);

  useEffect(() => {
    const handlePopState = () => {
      const parsed = parseLocation();
      setCurrentView(parsed.view);
      if (parsed.view === 'discover') {
        setSearchQuery(parsed.query);
      }
    };
    window.addEventListener('popstate', handlePopState);
    return () => window.removeEventListener('popstate', handlePopState);
  }, []);

  const updateActiveCourse = useCallback((course) => {
    setActiveCourse(course);
    try {
      if (course) {
        sessionStorage.setItem(STORAGE_ACTIVE_COURSE, JSON.stringify(course));
      } else {
        sessionStorage.removeItem(STORAGE_ACTIVE_COURSE);
      }
    } catch {
      // ignore storage quota errors
    }
  }, []);

  const updateSearchQuery = useCallback((query) => {
    setSearchQuery(query);
    try {
      if (query) {
        sessionStorage.setItem(STORAGE_SEARCH_QUERY, query);
      } else {
        sessionStorage.removeItem(STORAGE_SEARCH_QUERY);
      }
    } catch {
      // ignore storage quota errors
    }
  }, []);

  const handleNavigate = (view) => {
    setPreviousView(currentView);
    setCurrentView(view);
    syncHistory(view, {
      query: view === 'discover' ? searchQuery : '',
      course: activeCourse,
    });
  };

  const handleSearch = (query) => {
    updateSearchQuery(query);
    setPreviousView(currentView);
    setCurrentView('discover');
    syncHistory('discover', { query });
  };

  const handleWatchCourse = (course) => {
    updateActiveCourse(course);
    setPreviousView(currentView);
    setCurrentView('watch');
    syncHistory('watch', { course });
  };

  const handleAddToPlan = (course) => {
    if (!isAuthenticated) {
      setAuthModalState({ open: true, tab: 'login' });
      return;
    }
    if (course?.videoId) {
      setPlannerCourses((prev) => {
        const exists = prev.some((c) => c.videoId === course.videoId);
        const next = exists ? prev : [...prev, course];
        try {
          sessionStorage.setItem(STORAGE_PLANNER_COURSES, JSON.stringify(next));
        } catch {
          // ignore
        }
        return next;
      });
    }
    setPreviousView(currentView);
    setCurrentView('study-planner');
    syncHistory('study-planner');
  };

  const handleOpenPlaylistModal = (course) => {
    if (!isAuthenticated) {
      setAuthModalState({ open: true, tab: 'login' });
      return;
    }
    setPlaylistModalCourse(course);
  };

  const handleOpenAuth = (tab = 'login') => {
    setAuthModalState({ open: true, tab });
  };

  const handleOpenAssistant = (course) => {
    if (course) updateActiveCourse(course);
    setPreviousView(currentView);
    setCurrentView('ai-assistant');
    syncHistory('ai-assistant');
  };

  return (
    <div className="min-h-screen bg-surface text-on-surface">
      {currentView === 'dashboard' && (
        <Dashboard
          onNavigate={handleNavigate}
          onSearch={handleSearch}
          onWatchCourse={handleWatchCourse}
          onSaveCourse={handleOpenPlaylistModal}
          onAddToPlan={handleAddToPlan}
          onAuthClick={handleOpenAuth}
        />
      )}

      {(currentView === 'discover' || currentView === 'results') && (
        <Discover
          initialQuery={searchQuery}
          onNavigate={handleNavigate}
          onSearchQueryChange={(q) => {
            updateSearchQuery(q);
            syncHistory('discover', { query: q });
          }}
          onWatchCourse={handleWatchCourse}
          onSaveCourse={handleOpenPlaylistModal}
          onAddToPlan={handleAddToPlan}
          onAuthClick={handleOpenAuth}
        />
      )}

      {currentView === 'watch' && (
        <Watch
          course={activeCourse}
          onBack={() => {
            const target = previousView && previousView !== 'watch' ? previousView : 'discover';
            setCurrentView(target);
            syncHistory(target, { query: target === 'discover' ? searchQuery : '' });
          }}
          onSave={handleOpenPlaylistModal}
          onNavigate={handleNavigate}
          onWatchCourse={handleWatchCourse}
          onOpenAssistant={handleOpenAssistant}
          onAuthClick={handleOpenAuth}
        />
      )}

      {(currentView === 'my-learning' ||
        currentView === 'playlists' ||
        currentView === 'history') && (
        <MyLearning
          initialTab={currentView === 'history' ? 'history' : 'playlists'}
          onNavigate={handleNavigate}
          onSearch={handleSearch}
          onWatchCourse={handleWatchCourse}
          onAuthClick={handleOpenAuth}
        />
      )}

      {currentView === 'study-planner' && (
        <StudyPlanner
          preselectedCourses={plannerCourses}
          onNavigate={handleNavigate}
          onSearch={handleSearch}
          onWatchCourse={handleWatchCourse}
          onAuthClick={handleOpenAuth}
        />
      )}

      {currentView === 'ai-assistant' && (
        <AiAssistant
          activeCourse={activeCourse}
          onNavigate={handleNavigate}
          onSearch={handleSearch}
          onWatchCourse={handleWatchCourse}
          onAuthClick={handleOpenAuth}
        />
      )}

      {currentView === 'profile' && (
        <Profile
          onNavigate={handleNavigate}
          onSearch={handleSearch}
          onAuthClick={handleOpenAuth}
        />
      )}

      <AddToPlaylistModal
        isOpen={!!playlistModalCourse}
        course={playlistModalCourse}
        onClose={() => setPlaylistModalCourse(null)}
      />

      <AuthModal
        isOpen={authModalState.open}
        activeTab={authModalState.tab}
        onTabChange={(tab) => setAuthModalState((prev) => ({ ...prev, tab }))}
        onClose={() => setAuthModalState((prev) => ({ ...prev, open: false }))}
      />
    </div>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <AppContent />
    </AuthProvider>
  );
}
