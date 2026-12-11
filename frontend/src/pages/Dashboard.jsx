import React, { useState, useEffect, useMemo, useCallback } from 'react';
import AppShell from '../components/AppShell';
import CourseCard from '../components/CourseCard';
import { HOME_COURSES } from '../utils/dummyData';
import { formatDuration } from '../utils/formatters';
import { playlistApi } from '../api/playlistApi';
import { historyApi } from '../api/historyApi';
import { recommendationApi } from '../api/recommendationApi';
import { studyPlannerApi } from '../api/studyPlannerApi';
import { useAuth } from '../hooks/useAuth';

const BAR_HEIGHT_CLASSES = ['h-3', 'h-6', 'h-10', 'h-14', 'h-16'];

function buildWeeklyBars(historyItems) {
  const days = [];
  const now = new Date();
  for (let offset = 6; offset >= 0; offset -= 1) {
    const d = new Date(now);
    d.setDate(now.getDate() - offset);
    const key = d.toISOString().slice(0, 10);
    const label = d.toLocaleDateString('en-US', { weekday: 'narrow' });
    days.push({ key, day: label, count: 0 });
  }

  const dayMap = new Map(days.map((d) => [d.key, d]));
  historyItems.forEach((item) => {
    if (!item.watchedAt) return;
    const key = new Date(item.watchedAt).toISOString().slice(0, 10);
    const slot = dayMap.get(key);
    if (slot) slot.count += 1;
  });

  const maxCount = Math.max(...days.map((d) => d.count), 0);
  return days.map((d) => {
    if (d.count === 0 || maxCount === 0) {
      return { day: d.day, count: 0, height: 'h-3', active: false };
    }
    const idx = Math.min(
      BAR_HEIGHT_CLASSES.length - 1,
      Math.max(1, Math.round((d.count / maxCount) * (BAR_HEIGHT_CLASSES.length - 1)))
    );
    return {
      day: d.day,
      count: d.count,
      height: BAR_HEIGHT_CLASSES[idx],
      active: d.count === maxCount ? 'peak' : true,
    };
  });
}

export default function Dashboard({
  onNavigate,
  onSearch,
  onWatchCourse,
  onSaveCourse,
  onAddToPlan,
  onAuthClick,
}) {
  const { user, isAuthenticated } = useAuth();
  const [playlists, setPlaylists] = useState([]);
  const [history, setHistory] = useState([]);
  const [recommendations, setRecommendations] = useState(null);
  const [timeline, setTimeline] = useState(null);
  const [workspaceError, setWorkspaceError] = useState('');
  const [formattedDate] = useState(() =>
    new Date().toLocaleDateString('en-US', {
      weekday: 'long',
      month: 'short',
      day: 'numeric',
    })
  );

  const loadWorkspace = useCallback(async () => {
    setWorkspaceError('');
    try {
      const [plData, histData, recData, tlData] = await Promise.all([
        playlistApi.getPlaylists(),
        historyApi.getHistory(),
        recommendationApi.getRecommendations(false).catch(() => null),
        studyPlannerApi.getTimeline().catch(() => null),
      ]);
      setPlaylists(Array.isArray(plData) ? plData : []);
      setHistory(Array.isArray(histData) ? histData : []);
      setRecommendations(recData);
      setTimeline(tlData);
    } catch (err) {
      setWorkspaceError(
        err.response?.data?.message || 'Could not sync your playlists and watch history.'
      );
    }
  }, []);

  useEffect(() => {
    if (!isAuthenticated) {
      setPlaylists([]);
      setHistory([]);
      setRecommendations(null);
      setTimeline(null);
      setWorkspaceError('');
      return;
    }
    loadWorkspace();
  }, [isAuthenticated, loadWorkspace]);

  const firstName = user?.name ? user.name.split(' ')[0] : null;

  const featuredCourse =
    history.length > 0
      ? {
          ...history[0],
          level: history[0].completed ? 'Completed' : 'In Progress',
        }
      : HOME_COURSES[8];

  const queueItems =
    history.length > 1
      ? history.slice(1, 3)
      : [HOME_COURSES[4], HOME_COURSES[11]];

  const personalizedPreview = useMemo(() => {
    if (!isAuthenticated || !recommendations?.categories?.length) {
      return [];
    }
    const preferred =
      recommendations.categories.find((c) => c.id === 'recommended_for_you') ||
      recommendations.categories[0];
    return (preferred?.courses || []).slice(0, 2);
  }, [isAuthenticated, recommendations]);

  const recommendedNext =
    personalizedPreview.length > 0
      ? personalizedPreview.map((c) => ({
          ...c,
          id: c.videoId,
          aiReason: c.whyRecommended,
        }))
      : [HOME_COURSES[9], HOME_COURSES[10]];

  const upcomingSessions = useMemo(() => {
    const list = timeline?.sessions || [];
    return list.filter((s) => s.status === 'UPCOMING' || s.status === 'MISSED').slice(0, 3);
  }, [timeline]);

  const totalSavedItems = playlists.reduce(
    (sum, pl) => sum + (pl.items?.length || 0),
    0
  );

  const weeklyBars = useMemo(() => buildWeeklyBars(history), [history]);
  const weeklyLessonCount = weeklyBars.reduce((sum, b) => sum + b.count, 0);

  return (
    <AppShell
      activeView="dashboard"
      pageTitle="Dashboard"
      searchPlaceholder="Search courses, playlists, or notes..."
      onNavigate={onNavigate}
      onSearch={onSearch}
      onAuthClick={onAuthClick}
    >
      <main className="flex-1 px-gutter-lg lg:px-gutter-xl py-gutter-xl max-w-[1360px] w-full mx-auto flex flex-col gap-section">
        {workspaceError && (
          <div className="rounded-md bg-surface-container border border-error/30 px-gutter-md py-gutter-sm flex items-center justify-between gap-gutter-md text-error">
            <span className="font-body text-body-sm">{workspaceError}</span>
            <button
              type="button"
              onClick={loadWorkspace}
              className="font-label text-label-sm underline shrink-0"
            >
              Retry
            </button>
          </div>
        )}

        {/* Header & Compact Metric Strip */}
        <section
          aria-labelledby="welcome-heading"
          className="flex flex-col gap-gutter-lg pb-gutter-lg border-b border-outline-variant"
        >
          <div className="flex flex-col md:flex-row md:items-end justify-between gap-gutter-md">
            <div className="flex flex-col gap-gutter-xs">
              <p className="font-mono text-mono-sm text-on-surface-variant">
                {formattedDate} • {isAuthenticated ? 'Synced workspace' : 'Curated AI study workspace'}
              </p>
              <h2 id="welcome-heading" className="font-headline text-headline-lg text-on-surface">
                {firstName ? `Welcome back, ${firstName}` : 'Welcome to TrustTrace'}
              </h2>
            </div>

            <div className="grid grid-cols-2 sm:grid-cols-4 gap-gutter-lg md:gap-gutter-xl">
              <div className="flex flex-col gap-gutter-xs">
                <span className="font-label text-label-sm text-on-surface-variant">Curated tracks</span>
                <span className="font-headline text-headline-sm text-on-surface tabular-nums">
                  {HOME_COURSES.length}
                </span>
              </div>
              <div className="flex flex-col gap-gutter-xs">
                <span className="font-label text-label-sm text-on-surface-variant">Saved playlists</span>
                <span className="font-headline text-headline-sm text-on-surface tabular-nums">
                  {isAuthenticated ? playlists.length : '—'}
                </span>
              </div>
              <div className="flex flex-col gap-gutter-xs">
                <span className="font-label text-label-sm text-on-surface-variant">Queued courses</span>
                <span className="font-headline text-headline-sm text-on-surface tabular-nums">
                  {isAuthenticated ? totalSavedItems : '—'}
                </span>
              </div>
              <div className="flex flex-col gap-gutter-xs">
                <span className="font-label text-label-sm text-on-surface-variant">Plan progress</span>
                <span className="font-headline text-headline-sm text-success tabular-nums">
                  {isAuthenticated
                    ? timeline && timeline.totalSessions > 0
                      ? `${timeline.completionPercent}%`
                      : `${history.length} lessons`
                    : 'Sign in'}
                </span>
              </div>
            </div>
          </div>
        </section>

        {/* Centerpiece: Asymmetric Continue Learning */}
        <section aria-labelledby="continue-heading" className="flex flex-col gap-gutter-md">
          <div className="flex items-center justify-between">
            <h2 id="continue-heading" className="font-headline text-headline-sm text-on-surface">
              Continue learning
            </h2>
            <button
              type="button"
              onClick={() => onNavigate('history')}
              className="font-label text-label-md text-on-surface-variant hover:text-on-surface transition-colors duration-state-change"
            >
              Full history →
            </button>
          </div>

          <div className="grid grid-cols-1 xl:grid-cols-12 gap-gutter-xl items-start">
            {/* Dominant Featured Course */}
            <div
              onClick={() => onWatchCourse(featuredCourse)}
              role="button"
              tabIndex={0}
              onKeyDown={(e) => {
                if (e.key === 'Enter' || e.key === ' ') onWatchCourse(featuredCourse);
              }}
              className="xl:col-span-7 group flex flex-col gap-gutter-md cursor-pointer"
            >
              <div className="relative aspect-video rounded-md overflow-hidden bg-surface-container border border-outline-variant">
                <img
                  src={featuredCourse.thumbnailUrl}
                  alt={featuredCourse.title}
                  className="w-full h-full object-cover transition-transform duration-surface-enter ease-surface-enter group-hover:scale-[1.02]"
                />
                {featuredCourse.durationSeconds ? (
                  <span className="absolute bottom-gutter-md right-gutter-md px-gutter-sm py-gutter-xs rounded-sm bg-surface/90 text-on-surface font-mono text-mono-sm tabular-nums">
                    {formatDuration(featuredCourse.durationSeconds)}
                  </span>
                ) : null}
                <div className="absolute bottom-0 left-0 right-0 h-1 bg-surface-container-highest">
                  <div
                    className={`h-full ${featuredCourse.completed ? 'bg-success w-full' : 'bg-primary w-2/3'}`}
                  />
                </div>
              </div>

              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-gutter-md">
                <div className="flex flex-col gap-gutter-xs min-w-0">
                  <h3 className="font-headline text-headline-md text-on-surface group-hover:text-primary transition-colors duration-state-change">
                    {featuredCourse.title}
                  </h3>
                  <p className="font-body text-body-md text-on-surface-variant">
                    {featuredCourse.channelTitle}
                    {featuredCourse.level ? ` • ${featuredCourse.level}` : ''}
                  </p>
                </div>
                <span className="inline-flex items-center gap-gutter-xs px-gutter-md py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md group-hover:bg-highlight transition-colors duration-state-change shrink-0 w-fit">
                  <span className="material-symbols-outlined text-title-md material-symbols-filled" aria-hidden="true">
                    play_arrow
                  </span>
                  <span>{history.length > 0 ? 'Resume' : 'Start Lesson'}</span>
                </span>
              </div>
            </div>

            {/* Study Schedule Queue / Quick Links */}
            <div className="xl:col-span-5 flex flex-col divide-y divide-outline-variant border-t border-b border-outline-variant">
              {isAuthenticated && upcomingSessions.length > 0 ? (
                <>
                  <div className="py-gutter-sm flex items-center justify-between">
                    <span className="font-label text-label-sm text-secondary">
                      Upcoming study sessions
                    </span>
                    <button
                      type="button"
                      onClick={() => onNavigate('study-planner')}
                      className="font-label text-label-sm text-primary hover:text-highlight"
                    >
                      Open Planner →
                    </button>
                  </div>
                  {upcomingSessions.map((session) => (
                    <button
                      key={session.id}
                      type="button"
                      onClick={() => onNavigate('study-planner')}
                      className="py-gutter-md flex items-center justify-between gap-gutter-md group text-left w-full"
                    >
                      <div className="min-w-0 flex-1 flex flex-col gap-gutter-xs">
                        <div className="flex items-center gap-gutter-sm">
                          <span
                            className={`font-mono text-mono-sm ${
                              session.status === 'MISSED' ? 'text-error' : 'text-secondary'
                            }`}
                          >
                            {session.status} • {session.scheduledDate}
                          </span>
                          <span className="font-mono text-mono-sm text-on-surface-variant tabular-nums">
                            {session.estimatedMinutes}m
                          </span>
                        </div>
                        <h3 className="font-title text-title-sm text-on-surface group-hover:text-primary line-clamp-1">
                          {session.title}
                        </h3>
                      </div>
                      <span className="font-mono text-mono-sm text-on-surface-variant group-hover:text-primary shrink-0">
                        Open →
                      </span>
                    </button>
                  ))}
                </>
              ) : (
                queueItems.map((item) => (
                  <button
                    key={item.id || item.videoId}
                    type="button"
                    onClick={() => onWatchCourse(item)}
                    className="py-gutter-md flex items-center gap-gutter-md group text-left w-full"
                  >
                    <div className="relative w-32 aspect-video rounded-sm overflow-hidden bg-surface-container shrink-0 border border-outline-variant">
                      <img
                        src={item.thumbnailUrl}
                        alt={item.title}
                        className="w-full h-full object-cover"
                      />
                      <div className="absolute bottom-0 left-0 right-0 h-0.5 bg-surface-container-highest">
                        <div
                          className={`h-full ${item.completed ? 'bg-success w-full' : 'bg-secondary w-1/3'}`}
                        />
                      </div>
                    </div>
                    <div className="min-w-0 flex-1 flex flex-col gap-gutter-xs">
                      <h3 className="font-title text-title-md text-on-surface group-hover:text-primary transition-colors duration-state-change line-clamp-1">
                        {item.title}
                      </h3>
                      <p className="font-body text-body-sm text-on-surface-variant truncate">
                        {item.channelTitle}
                        {item.durationSeconds ? ` • ${formatDuration(item.durationSeconds)}` : ''}
                      </p>
                    </div>
                    <span className="font-mono text-mono-sm text-on-surface-variant group-hover:text-primary shrink-0">
                      Watch →
                    </span>
                  </button>
                ))
              )}

              <button
                type="button"
                onClick={() => onNavigate('ai-assistant')}
                className="py-gutter-md flex items-center justify-between gap-gutter-md group text-left w-full"
              >
                <div className="flex items-center gap-gutter-sm min-w-0">
                  <span className="material-symbols-outlined text-title-lg text-primary shrink-0" aria-hidden="true">
                    auto_awesome
                  </span>
                  <div className="min-w-0">
                    <p className="font-title text-title-sm text-on-surface group-hover:text-primary transition-colors duration-state-change">
                      Review concepts with AI Study Assistant
                    </p>
                    <p className="font-body text-body-sm text-on-surface-variant truncate">
                      Ask about timestamps, formulas, or quiz questions
                    </p>
                  </div>
                </div>
                <span className="font-label text-label-sm text-on-surface-variant group-hover:text-on-surface shrink-0">
                  Open →
                </span>
              </button>
            </div>
          </div>
        </section>

        {/* Secondary Tier: Active Playlists + Weekly Cadence + Personalized Recommendations */}
        <section className="grid grid-cols-1 xl:grid-cols-12 gap-gutter-xl pt-gutter-lg border-t border-outline-variant">
          {/* Playlists & Weekly Activity */}
          <div className="xl:col-span-5 flex flex-col gap-gutter-lg">
            <div className="flex flex-col gap-gutter-md">
              <div className="flex items-center justify-between">
                <h2 className="font-headline text-headline-sm text-on-surface">Active playlists</h2>
                <button
                  type="button"
                  onClick={() => onNavigate('playlists')}
                  className="font-label text-label-sm text-on-surface-variant hover:text-on-surface"
                >
                  {isAuthenticated ? `All ${playlists.length}` : 'View library →'}
                </button>
              </div>

              <div className="flex flex-col divide-y divide-outline-variant">
                {isAuthenticated && playlists.length > 0 ? (
                  playlists.slice(0, 3).map((pl) => (
                    <button
                      key={pl.id}
                      type="button"
                      onClick={() => onNavigate('playlists')}
                      className="py-gutter-sm flex items-center justify-between gap-gutter-md hover:text-primary transition-colors duration-state-change text-left w-full"
                    >
                      <div className="min-w-0">
                        <p className="font-title text-title-sm text-on-surface truncate">{pl.name}</p>
                        <p className="font-body text-body-sm text-on-surface-variant">
                          {pl.items?.length || 0} saved courses
                        </p>
                      </div>
                      <span className="font-mono text-mono-sm text-secondary tabular-nums">Open →</span>
                    </button>
                  ))
                ) : (
                  <div className="py-gutter-md flex flex-col gap-gutter-sm">
                    <p className="font-body text-body-sm text-on-surface-variant">
                      {isAuthenticated
                        ? 'No playlists created yet. Save any course to organize your semester tracks.'
                        : 'Sign in to build custom YouTube course playlists and track completion.'}
                    </p>
                    <button
                      type="button"
                      onClick={() => (isAuthenticated ? onNavigate('discover') : onAuthClick?.('login'))}
                      className="self-start font-label text-label-sm text-primary hover:text-highlight"
                    >
                      {isAuthenticated ? 'Discover courses →' : 'Sign in now →'}
                    </button>
                  </div>
                )}
              </div>
            </div>

            {/* Real Weekly Watch Activity */}
            <div className="flex flex-col gap-gutter-sm pt-gutter-md border-t border-outline-variant">
              <div className="flex items-center justify-between">
                <span className="font-label text-label-md text-on-surface">Weekly study activity</span>
                <span className="font-mono text-mono-sm text-on-surface-variant tabular-nums">
                  {isAuthenticated
                    ? `${weeklyLessonCount} ${weeklyLessonCount === 1 ? 'lesson' : 'lessons'} (7d)`
                    : 'Sign in to track'}
                </span>
              </div>
              <div className="grid grid-cols-7 gap-gutter-sm items-end h-20 pt-gutter-sm">
                {weeklyBars.map((bar, idx) => (
                  <div
                    key={idx}
                    title={`${bar.count} ${bar.count === 1 ? 'lesson' : 'lessons'}`}
                    className="flex flex-col items-center gap-gutter-xs h-full justify-end"
                  >
                    <div
                      className={`w-full rounded-sm ${bar.height} ${
                        bar.active === 'peak'
                          ? 'bg-primary'
                          : bar.active
                          ? 'bg-primary/80'
                          : 'bg-surface-container-highest'
                      }`}
                    />
                    <span
                      className={`font-mono text-mono-sm ${
                        bar.active === 'peak' ? 'text-on-surface' : 'text-on-surface-variant'
                      }`}
                    >
                      {bar.day}
                    </span>
                  </div>
                ))}
              </div>
            </div>
          </div>

          {/* Personalized Recommendations */}
          <div className="xl:col-span-7 flex flex-col gap-gutter-md">
            <div className="flex items-center justify-between">
              <div>
                <h2 className="font-headline text-headline-sm text-on-surface">
                  {personalizedPreview.length > 0 ? 'Recommended for you' : 'Recommended next'}
                </h2>
                {recommendations?.profileSummary && (
                  <p className="font-mono text-mono-sm text-on-surface-variant">
                    {recommendations.profileSummary}
                    {recommendations.aiGenerated ? ' • Groq AI' : ' • Rule-based'}
                  </p>
                )}
              </div>
              <button
                type="button"
                onClick={() => onNavigate('discover')}
                className="font-label text-label-sm text-on-surface-variant hover:text-on-surface"
              >
                Explore all →
              </button>
            </div>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-gutter-lg items-stretch">
              {recommendedNext.map((course) => (
                <div key={course.id || course.videoId} className="flex flex-col gap-gutter-xs">
                  <CourseCard
                    course={course}
                    badgeText={course.supportsGoal || course.level}
                    onWatch={onWatchCourse}
                    onSave={onSaveCourse}
                  />
                  {onAddToPlan && (
                    <button
                      type="button"
                      onClick={() => onAddToPlan(course)}
                      className="self-start font-label text-label-sm text-secondary hover:text-primary"
                    >
                      + Add to study plan
                    </button>
                  )}
                </div>
              ))}
            </div>
          </div>
        </section>
      </main>
    </AppShell>
  );
}
