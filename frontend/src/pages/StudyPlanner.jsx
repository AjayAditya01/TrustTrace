import React, { useState, useEffect, useCallback, useMemo } from 'react';
import AppShell from '../components/AppShell';
import { studyPlannerApi } from '../api/studyPlannerApi';
import { profileApi } from '../api/profileApi';
import { playlistApi } from '../api/playlistApi';
import { recommendationApi } from '../api/recommendationApi';
import { HOME_COURSES } from '../utils/dummyData';
import { formatDuration } from '../utils/formatters';
import { useAuth } from '../hooks/useAuth';

const DAY_OPTIONS = ['MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT', 'SUN'];

function defaultTargetDate(daysAhead = 21) {
  const d = new Date();
  d.setDate(d.getDate() + daysAhead);
  return d.toISOString().slice(0, 10);
}

function todayIso() {
  return new Date().toISOString().slice(0, 10);
}

function statusStyles(status) {
  switch (status) {
    case 'COMPLETED':
      return 'bg-success-container text-on-success-container border-success/40';
    case 'MISSED':
      return 'bg-error/15 text-error border-error/40';
    case 'SKIPPED':
      return 'bg-surface-container-high text-on-surface-variant border-outline-variant';
    default:
      return 'bg-primary-container text-on-primary-container border-primary/40';
  }
}

export default function StudyPlanner({
  preselectedCourses = [],
  onNavigate,
  onSearch,
  onWatchCourse,
  onAuthClick,
}) {
  const { isAuthenticated } = useAuth();
  const [timeline, setTimeline] = useState(null);
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  // Course pool for creating plans
  const [availableCourses, setAvailableCourses] = useState([]);
  const [selectedVideoIds, setSelectedVideoIds] = useState(() =>
    preselectedCourses.map((c) => c.videoId).filter(Boolean)
  );

  // Plan generator state
  const [showGenerator, setShowGenerator] = useState(false);
  const [planTitle, setPlanTitle] = useState('');
  const [learningGoal, setLearningGoal] = useState('Placements & Interviews');
  const [skillLevel, setSkillLevel] = useState('Beginner');
  const [dailyMinutes, setDailyMinutes] = useState(60);
  const [preferredDays, setPreferredDays] = useState(['MON', 'TUE', 'WED', 'THU', 'FRI']);
  const [targetDate, setTargetDate] = useState(() => defaultTargetDate(21));
  const [creatingPlan, setCreatingPlan] = useState(false);

  // Timeline view & active plan
  const [selectedPlanId, setSelectedPlanId] = useState(null);
  const [viewMode, setViewMode] = useState('daily'); // 'daily' | 'weekly'
  const [statusFilter, setStatusFilter] = useState('all'); // 'all' | 'UPCOMING' | 'MISSED' | 'COMPLETED'

  // Rebalance controls
  const [showRebalance, setShowRebalance] = useState(false);
  const [rebalanceDaily, setRebalanceDaily] = useState(60);
  const [rebalanceDays, setRebalanceDays] = useState(['MON', 'TUE', 'WED', 'THU', 'FRI']);
  const [rebalanceTarget, setRebalanceTarget] = useState(() => defaultTargetDate(21));
  const [rebalancing, setRebalancing] = useState(false);

  // Per-session inline controls
  const [rescheduleTargetId, setRescheduleTargetId] = useState(null);
  const [rescheduleDate, setRescheduleDate] = useState(todayIso);
  const [actualMinsBySession, setActualMinsBySession] = useState({});
  const [busySessionId, setBusySessionId] = useState(null);

  const showToast = (msg) => {
    setSuccessMsg(msg);
    setTimeout(() => setSuccessMsg(''), 3500);
  };

  useEffect(() => {
    if (preselectedCourses.length > 0) {
      setSelectedVideoIds((prev) => {
        const merged = new Set(prev);
        preselectedCourses.forEach((c) => {
          if (c.videoId) merged.add(c.videoId);
        });
        return Array.from(merged);
      });
      setShowGenerator(true);
    }
  }, [preselectedCourses]);

  const loadPlannerData = useCallback(async () => {
    setLoading(true);
    setErrorMsg('');
    try {
      const [tlData, prefsData, playlistsData, recData] = await Promise.all([
        studyPlannerApi.getTimeline(),
        profileApi.getPreferences().catch(() => null),
        playlistApi.getPlaylists().catch(() => []),
        recommendationApi.getRecommendations(false).catch(() => null),
      ]);

      setTimeline(tlData);
      const plans = tlData?.plans || [];
      if (plans.length === 0) {
        setShowGenerator(true);
      } else {
        setSelectedPlanId((prev) =>
          prev && plans.some((p) => p.id === prev) ? prev : plans[0].id
        );
      }

      if (prefsData) {
        setLearningGoal(prefsData.learningGoal || 'Placements & Interviews');
        setSkillLevel(prefsData.skillLevel || 'Beginner');
        setDailyMinutes(prefsData.dailyStudyMinutes || 60);
        if (prefsData.preferredStudyDays) {
          const parsedDays = prefsData.preferredStudyDays
            .split(',')
            .map((d) => d.trim().toUpperCase())
            .filter((d) => DAY_OPTIONS.includes(d));
          if (parsedDays.length > 0) setPreferredDays(parsedDays);
        }
      }

      // Build deduplicated course pool from preselected, playlists, recommendations, and catalog
      const courseMap = new Map();
      const addCandidate = (c, sourceTag) => {
        if (!c?.videoId || courseMap.has(c.videoId)) return;
        courseMap.set(c.videoId, {
          videoId: c.videoId,
          title: c.title,
          channelTitle: c.channelTitle || 'YouTube',
          thumbnailUrl: c.thumbnailUrl || '',
          durationSeconds: c.durationSeconds || null,
          sourceTag,
        });
      };

      preselectedCourses.forEach((c) => addCandidate(c, 'Selected'));
      (Array.isArray(playlistsData) ? playlistsData : []).forEach((pl) => {
        (pl.items || []).forEach((item) => addCandidate(item, `Playlist: ${pl.name}`));
      });
      (recData?.categories || []).forEach((cat) => {
        (cat.courses || []).forEach((c) => addCandidate(c, cat.title));
      });
      HOME_COURSES.forEach((c) => addCandidate(c, 'Catalog'));

      setAvailableCourses(Array.from(courseMap.values()));
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Failed to load study planner.');
    } finally {
      setLoading(false);
    }
  }, [preselectedCourses]);

  useEffect(() => {
    if (isAuthenticated) {
      loadPlannerData();
    } else {
      setTimeline(null);
      setErrorMsg('');
    }
  }, [isAuthenticated, loadPlannerData]);

  const plans = timeline?.plans || [];
  const activePlan = useMemo(
    () => plans.find((p) => p.id === selectedPlanId) || plans[0] || null,
    [plans, selectedPlanId]
  );

  useEffect(() => {
    if (activePlan) {
      setRebalanceDaily(activePlan.dailyMinutes || 60);
      if (activePlan.preferredDays) {
        setRebalanceDays(
          activePlan.preferredDays
            .split(',')
            .map((d) => d.trim().toUpperCase())
            .filter((d) => DAY_OPTIONS.includes(d))
        );
      }
      if (activePlan.targetDate) {
        setRebalanceTarget(activePlan.targetDate);
      }
    }
  }, [activePlan]);

  const toggleDayInList = (day, list, setter) => {
    setter(
      list.includes(day)
        ? list.length > 1
          ? list.filter((d) => d !== day)
          : list
        : DAY_OPTIONS.filter((d) => list.includes(d) || d === day)
    );
  };

  const toggleCourseSelection = (videoId) => {
    setSelectedVideoIds((prev) =>
      prev.includes(videoId) ? prev.filter((id) => id !== videoId) : [...prev, videoId]
    );
  };

  const handleGeneratePlan = async (e) => {
    e.preventDefault();
    if (selectedVideoIds.length === 0) {
      setErrorMsg('Select at least one course to generate a study plan.');
      return;
    }

    setCreatingPlan(true);
    setErrorMsg('');
    try {
      const selectedCourses = selectedVideoIds
        .map((vid) => availableCourses.find((c) => c.videoId === vid))
        .filter(Boolean)
        .map((c) => ({
          videoId: c.videoId,
          title: c.title,
          channelTitle: c.channelTitle,
          thumbnailUrl: c.thumbnailUrl,
          durationSeconds: c.durationSeconds,
        }));

      const created = await studyPlannerApi.createPlan({
        title: planTitle.trim() || undefined,
        learningGoal: learningGoal.trim(),
        skillLevel,
        dailyMinutes: Number(dailyMinutes) || 60,
        preferredDays: preferredDays.join(','),
        startDate: todayIso(),
        targetDate,
        courses: selectedCourses,
      });

      setSelectedPlanId(created.id);
      setPlanTitle('');
      setShowGenerator(false);
      await loadPlannerData();
      showToast(`Generated study plan "${created.title}" with ${created.sessions?.length || 0} sessions.`);
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Could not generate study plan.');
    } finally {
      setCreatingPlan(false);
    }
  };

  const handleRebalance = async (lighterPace = false) => {
    if (!activePlan) return;
    setRebalancing(true);
    setErrorMsg('');
    try {
      const updated = await studyPlannerApi.rebalancePlan(activePlan.id, {
        dailyMinutes: Number(rebalanceDaily) || activePlan.dailyMinutes,
        preferredDays: rebalanceDays.join(','),
        targetDate: rebalanceTarget,
        lighterPace,
      });
      await loadPlannerData();
      setShowRebalance(false);
      showToast(updated.adaptationNote || 'Study schedule rebalanced.');
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Could not rebalance study plan.');
    } finally {
      setRebalancing(false);
    }
  };

  const handleCompleteSession = async (session) => {
    const planId = session.planId || activePlan?.id;
    if (!planId) return;
    setBusySessionId(session.id);
    setErrorMsg('');
    try {
      const actual = actualMinsBySession[session.id];
      await studyPlannerApi.completeSession(planId, session.id, actual);
      await loadPlannerData();
      showToast(`Completed "${session.title}". Progress updated.`);
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Failed to mark session completed.');
    } finally {
      setBusySessionId(null);
    }
  };

  const handleRescheduleSession = async (session) => {
    const planId = session.planId || activePlan?.id;
    if (!planId || !rescheduleDate) return;
    setBusySessionId(session.id);
    setErrorMsg('');
    try {
      await studyPlannerApi.rescheduleSession(planId, session.id, rescheduleDate);
      setRescheduleTargetId(null);
      await loadPlannerData();
      showToast(`Rescheduled "${session.title}" to ${rescheduleDate}.`);
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Failed to reschedule session.');
    } finally {
      setBusySessionId(null);
    }
  };

  const handleSkipSession = async (session) => {
    const planId = session.planId || activePlan?.id;
    if (!planId) return;
    setBusySessionId(session.id);
    setErrorMsg('');
    try {
      await studyPlannerApi.skipSession(planId, session.id);
      await loadPlannerData();
      showToast(`Skipped "${session.title}".`);
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Failed to skip session.');
    } finally {
      setBusySessionId(null);
    }
  };

  const handleDeletePlan = async (plan) => {
    if (!window.confirm(`Delete study plan "${plan.title}"?`)) return;
    setErrorMsg('');
    try {
      await studyPlannerApi.deletePlan(plan.id);
      setSelectedPlanId(null);
      await loadPlannerData();
      showToast(`Deleted "${plan.title}".`);
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Could not delete plan.');
    }
  };

  const activeSessions = useMemo(() => {
    const raw = activePlan ? activePlan.sessions || [] : timeline?.sessions || [];
    if (statusFilter === 'all') return raw;
    return raw.filter((s) => s.status === statusFilter);
  }, [activePlan, timeline, statusFilter]);

  const groupedByDate = useMemo(() => {
    const map = new Map();
    activeSessions.forEach((s) => {
      const key = s.scheduledDate || 'Unscheduled';
      if (!map.has(key)) map.set(key, []);
      map.get(key).push(s);
    });
    return Array.from(map.entries());
  }, [activeSessions]);

  const groupedByWeek = useMemo(() => {
    const map = new Map();
    activeSessions.forEach((s) => {
      const wk = s.weekNumber || 1;
      if (!map.has(wk)) map.set(wk, []);
      map.get(wk).push(s);
    });
    return Array.from(map.entries()).sort((a, b) => a[0] - b[0]);
  }, [activeSessions]);

  const activeMilestonesByWeek = useMemo(() => {
    const map = new Map();
    const list = activePlan ? activePlan.milestones || [] : timeline?.milestones || [];
    list.forEach((m) => map.set(m.weekNumber, m));
    return map;
  }, [activePlan, timeline]);

  const openSessionCourse = (session) => {
    if (!session.videoId) return;
    onWatchCourse?.({
      videoId: session.videoId,
      title: session.courseTitle || session.title,
      channelTitle: session.channelTitle || 'YouTube',
      thumbnailUrl:
        session.thumbnailUrl ||
        'https://images.unsplash.com/photo-1516116211227-bbc13c744ef5?w=640&q=80',
      level: activePlan?.skillLevel,
    });
  };

  return (
    <AppShell
      activeView="study-planner"
      pageTitle="Study Planner & Timeline"
      searchPlaceholder="Search courses, playlists, or notes..."
      onNavigate={onNavigate}
      onSearch={onSearch}
      onAuthClick={onAuthClick}
    >
      <main className="flex-1 px-gutter-lg lg:px-gutter-xl py-gutter-xl max-w-[1360px] w-full mx-auto flex flex-col gap-section">
        {/* Header */}
        <section className="flex flex-col sm:flex-row sm:items-end justify-between gap-gutter-md pb-gutter-lg border-b border-outline-variant">
          <div>
            <h2 className="font-headline text-headline-lg text-on-surface">
              Intelligent Study Planner
            </h2>
            <p className="font-body text-body-md text-on-surface-variant pt-gutter-xs">
              Decompose courses into daily time-boxed study sessions, track milestones, and adapt when life shifts your schedule.
            </p>
          </div>
          {isAuthenticated && (
            <button
              type="button"
              onClick={() => setShowGenerator((prev) => !prev)}
              className="inline-flex items-center justify-center gap-gutter-xs px-gutter-md py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight transition-colors duration-state-change shrink-0"
            >
              <span className="material-symbols-outlined text-title-md" aria-hidden="true">
                {showGenerator ? 'close' : 'add'}
              </span>
              <span>{showGenerator ? 'Close Builder' : 'New Study Plan'}</span>
            </button>
          )}
        </section>

        {errorMsg && (
          <div className="rounded bg-error/10 border border-error/30 px-gutter-md py-gutter-sm text-error font-body text-body-sm">
            {errorMsg}
          </div>
        )}

        {successMsg && (
          <div className="rounded bg-success-container border border-success/30 px-gutter-md py-gutter-sm text-on-success-container font-body text-body-sm">
            {successMsg}
          </div>
        )}

        {!isAuthenticated ? (
          <section className="rounded-md bg-surface-container border border-outline-variant p-gutter-xl flex flex-col items-start gap-gutter-md">
            <h3 className="font-headline text-headline-sm text-on-surface">
              Sign in to build your personalized study timeline
            </h3>
            <p className="font-body text-body-md text-on-surface-variant max-w-prose">
              Save your daily study availability, decompose multi-hour YouTube courses into realistic sessions, and track completion milestones.
            </p>
            <button
              type="button"
              onClick={() => onAuthClick?.('login')}
              className="px-gutter-md py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight transition-colors duration-state-change"
            >
              Sign In
            </button>
          </section>
        ) : loading && !timeline ? (
          <div className="py-16 flex flex-col items-center justify-center gap-gutter-md">
            <div className="w-8 h-8 rounded-full border-2 border-outline-variant border-t-primary animate-spin" />
            <p className="font-body text-body-sm text-on-surface-variant">
              Loading your study schedule and milestones...
            </p>
          </div>
        ) : (
          <>
            {/* Progress & Adaptation Metrics Strip */}
            {timeline && timeline.totalSessions > 0 && (
              <section aria-label="Study progress summary" className="flex flex-col gap-gutter-md">
                <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-gutter-md">
                  <div className="rounded-md bg-surface-container border border-outline-variant p-gutter-md">
                    <span className="font-label text-label-sm text-on-surface-variant">Progress</span>
                    <p className="font-headline text-headline-md text-primary tabular-nums">
                      {timeline.completionPercent}%
                    </p>
                  </div>
                  <div className="rounded-md bg-surface-container border border-outline-variant p-gutter-md">
                    <span className="font-label text-label-sm text-on-surface-variant">Completed</span>
                    <p className="font-headline text-headline-md text-success tabular-nums">
                      {timeline.completedCount}/{timeline.totalSessions}
                    </p>
                  </div>
                  <div className="rounded-md bg-surface-container border border-outline-variant p-gutter-md">
                    <span className="font-label text-label-sm text-on-surface-variant">Upcoming</span>
                    <p className="font-headline text-headline-md text-on-surface tabular-nums">
                      {timeline.upcomingCount}
                    </p>
                  </div>
                  <div className="rounded-md bg-surface-container border border-outline-variant p-gutter-md">
                    <span className="font-label text-label-sm text-on-surface-variant">Missed</span>
                    <p className={`font-headline text-headline-md tabular-nums ${timeline.missedCount > 0 ? 'text-error' : 'text-on-surface'}`}>
                      {timeline.missedCount}
                    </p>
                  </div>
                  <div className="rounded-md bg-surface-container border border-outline-variant p-gutter-md">
                    <span className="font-label text-label-sm text-on-surface-variant">Actual vs Est.</span>
                    <p className="font-headline text-headline-sm text-on-surface tabular-nums">
                      {timeline.actualTotalMinutes}m / {timeline.estimatedTotalMinutes}m
                    </p>
                  </div>
                  <div className="rounded-md bg-surface-container border border-outline-variant p-gutter-md">
                    <span className="font-label text-label-sm text-on-surface-variant">Study Streak</span>
                    <p className="font-headline text-headline-md text-secondary tabular-nums">
                      {timeline.currentStreakDays}d
                    </p>
                  </div>
                </div>

                {/* Overall Progress Bar */}
                <div className="h-1.5 w-full rounded-full bg-surface-container-highest overflow-hidden">
                  <div
                    className="h-full bg-primary transition-all duration-surface-enter"
                    style={{ width: `${timeline.completionPercent}%` }}
                  />
                </div>

                {/* Adaptive Insights */}
                {timeline.adaptationInsights?.length > 0 && (
                  <div className="rounded-md bg-surface-container border border-outline-variant p-gutter-md flex flex-col sm:flex-row sm:items-center justify-between gap-gutter-md">
                    <div className="flex flex-col gap-gutter-xs">
                      <span className="font-mono text-mono-sm text-secondary">Adaptive Pacing Insights</span>
                      {timeline.adaptationInsights.map((insight, idx) => (
                        <p key={idx} className="font-body text-body-sm text-on-surface">
                          {insight}
                        </p>
                      ))}
                    </div>
                    {activePlan && timeline.missedCount > 0 && (
                      <button
                        type="button"
                        disabled={rebalancing}
                        onClick={() => handleRebalance(true)}
                        className="px-gutter-md py-gutter-xs rounded bg-primary text-on-primary font-label text-label-sm hover:bg-highlight disabled:opacity-50 shrink-0"
                      >
                        {rebalancing ? 'Adapting...' : 'Apply Lighter Pace'}
                      </button>
                    )}
                  </div>
                )}
              </section>
            )}

            {/* Plan Generator Form */}
            {showGenerator && (
              <section
                aria-labelledby="plan-generator-heading"
                className="rounded-md bg-surface-container border border-outline-variant p-gutter-lg flex flex-col gap-gutter-lg"
              >
                <div className="border-b border-outline-variant pb-gutter-sm">
                  <h3 id="plan-generator-heading" className="font-headline text-headline-sm text-on-surface">
                    Generate Personalized Study Plan
                  </h3>
                  <p className="font-body text-body-sm text-on-surface-variant pt-gutter-xs">
                    Select courses, daily time budget, preferred study days, and target date. Long courses are automatically split into manageable blocks with revision checkpoints.
                  </p>
                </div>

                <form onSubmit={handleGeneratePlan} className="flex flex-col gap-gutter-md">
                  <div className="grid grid-cols-1 md:grid-cols-3 gap-gutter-md">
                    <div className="flex flex-col gap-gutter-xs">
                      <label htmlFor="plan-goal" className="font-label text-label-sm text-on-surface-variant">
                        Learning Goal
                      </label>
                      <input
                        id="plan-goal"
                        type="text"
                        required
                        value={learningGoal}
                        onChange={(e) => setLearningGoal(e.target.value)}
                        placeholder="e.g. Learn React for Capstones"
                        className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-sm text-on-surface focus:border-primary focus:outline-none"
                      />
                    </div>

                    <div className="flex flex-col gap-gutter-xs">
                      <label htmlFor="plan-title" className="font-label text-label-sm text-on-surface-variant">
                        Plan Name (optional)
                      </label>
                      <input
                        id="plan-title"
                        type="text"
                        value={planTitle}
                        onChange={(e) => setPlanTitle(e.target.value)}
                        placeholder="e.g. Semester 6 React Sprint"
                        className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-sm text-on-surface focus:border-primary focus:outline-none"
                      />
                    </div>

                    <div className="flex flex-col gap-gutter-xs">
                      <label htmlFor="plan-level" className="font-label text-label-sm text-on-surface-variant">
                        Skill Level
                      </label>
                      <select
                        id="plan-level"
                        value={skillLevel}
                        onChange={(e) => setSkillLevel(e.target.value)}
                        className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-sm text-on-surface focus:border-primary focus:outline-none"
                      >
                        <option value="Beginner">Beginner</option>
                        <option value="Intermediate">Intermediate</option>
                        <option value="Advanced">Advanced</option>
                      </select>
                    </div>
                  </div>

                  <div className="grid grid-cols-1 md:grid-cols-3 gap-gutter-md items-start">
                    <div className="flex flex-col gap-gutter-xs">
                      <label htmlFor="plan-daily-mins" className="font-label text-label-sm text-on-surface-variant">
                        Daily Available Time (minutes)
                      </label>
                      <input
                        id="plan-daily-mins"
                        type="number"
                        min={15}
                        max={480}
                        step={15}
                        required
                        value={dailyMinutes}
                        onChange={(e) => setDailyMinutes(e.target.value)}
                        className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-sm text-on-surface focus:border-primary focus:outline-none"
                      />
                    </div>

                    <div className="flex flex-col gap-gutter-xs">
                      <label htmlFor="plan-target-date" className="font-label text-label-sm text-on-surface-variant">
                        Target Completion Date
                      </label>
                      <input
                        id="plan-target-date"
                        type="date"
                        min={todayIso()}
                        required
                        value={targetDate}
                        onChange={(e) => setTargetDate(e.target.value)}
                        className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-sm text-on-surface focus:border-primary focus:outline-none"
                      />
                    </div>

                    <div className="flex flex-col gap-gutter-xs">
                      <span className="font-label text-label-sm text-on-surface-variant">Preferred Study Days</span>
                      <div className="flex flex-wrap gap-gutter-xs pt-gutter-xs">
                        {DAY_OPTIONS.map((day) => {
                          const active = preferredDays.includes(day);
                          return (
                            <button
                              key={day}
                              type="button"
                              aria-pressed={active}
                              onClick={() => toggleDayInList(day, preferredDays, setPreferredDays)}
                              className={`px-gutter-sm py-gutter-xs rounded font-mono text-mono-sm border ${
                                active
                                  ? 'bg-primary-container border-primary/50 text-on-primary-container'
                                  : 'bg-surface-container-low border-outline-variant text-on-surface-variant'
                              }`}
                            >
                              {day}
                            </button>
                          );
                        })}
                      </div>
                    </div>
                  </div>

                  {/* Course selection list */}
                  <div className="flex flex-col gap-gutter-xs">
                    <span className="font-label text-label-sm text-on-surface-variant">
                      Select Courses ({selectedVideoIds.length} selected)
                    </span>
                    <div className="grid grid-cols-1 md:grid-cols-2 gap-gutter-sm max-h-64 overflow-y-auto p-gutter-sm rounded bg-surface-container-low border border-outline-variant">
                      {availableCourses.map((course) => {
                        const checked = selectedVideoIds.includes(course.videoId);
                        return (
                          <label
                            key={course.videoId}
                            className={`flex items-start gap-gutter-sm p-gutter-sm rounded border cursor-pointer transition-colors ${
                              checked
                                ? 'bg-surface-container border-primary/60'
                                : 'bg-surface/40 border-outline-variant hover:border-outline'
                            }`}
                          >
                            <input
                              type="checkbox"
                              checked={checked}
                              onChange={() => toggleCourseSelection(course.videoId)}
                              className="mt-1 accent-primary"
                            />
                            <div className="min-w-0 flex-1">
                              <p className="font-title text-title-sm text-on-surface line-clamp-1">
                                {course.title}
                              </p>
                              <p className="font-mono text-mono-sm text-on-surface-variant">
                                {course.channelTitle} •{' '}
                                {course.durationSeconds
                                  ? formatDuration(course.durationSeconds)
                                  : '~60m (est.)'}{' '}
                                • {course.sourceTag}
                              </p>
                            </div>
                          </label>
                        );
                      })}
                    </div>
                  </div>

                  <div className="flex items-center justify-end gap-gutter-sm">
                    <button
                      type="submit"
                      disabled={creatingPlan || selectedVideoIds.length === 0}
                      className="px-gutter-lg py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight disabled:opacity-50 transition-colors duration-state-change"
                    >
                      {creatingPlan ? 'Generating Study Plan...' : 'Generate Study Plan'}
                    </button>
                  </div>
                </form>
              </section>
            )}

            {/* Active Plan Header & Timeline */}
            {plans.length === 0 ? (
              <div className="rounded-md bg-surface-container border border-outline-variant p-gutter-xl text-center flex flex-col items-center gap-gutter-sm">
                <p className="font-headline text-headline-sm text-on-surface">No study plans yet</p>
                <p className="font-body text-body-md text-on-surface-variant max-w-prose">
                  Use the generator above to pick your courses and daily study time. TrustTrace will build a realistic day-by-day schedule with milestones.
                </p>
              </div>
            ) : (
              <section className="flex flex-col gap-gutter-lg">
                {/* Plan selector & controls */}
                <div className="rounded-md bg-surface-container border border-outline-variant p-gutter-md flex flex-col lg:flex-row lg:items-center justify-between gap-gutter-md">
                  <div className="flex flex-col gap-gutter-xs min-w-0">
                    <div className="flex flex-wrap items-center gap-gutter-sm">
                      {plans.length > 1 ? (
                        <select
                          aria-label="Active study plan"
                          value={activePlan?.id || ''}
                          onChange={(e) => setSelectedPlanId(Number(e.target.value))}
                          className="bg-surface-container-low border border-outline-variant rounded px-gutter-sm py-gutter-xs font-headline text-headline-sm text-on-surface focus:border-primary focus:outline-none"
                        >
                          {plans.map((p) => (
                            <option key={p.id} value={p.id}>
                              {p.title}
                            </option>
                          ))}
                        </select>
                      ) : (
                        <h3 className="font-headline text-headline-sm text-on-surface">
                          {activePlan?.title}
                        </h3>
                      )}
                      <span className="font-mono text-mono-sm text-secondary">
                        {activePlan?.aiGenerated ? 'AI-Labeled Schedule' : 'Deterministic Schedule'}
                      </span>
                    </div>
                    <p className="font-body text-body-sm text-on-surface-variant">
                      Goal: {activePlan?.learningGoal} • {activePlan?.dailyMinutes}m/day ({activePlan?.preferredDays}) • Target: {activePlan?.targetDate}
                    </p>
                    {activePlan?.adaptationNote && (
                      <p className="font-mono text-mono-sm text-warning pt-gutter-xs">
                        {activePlan.adaptationNote}
                      </p>
                    )}
                  </div>

                  <div className="flex flex-wrap items-center gap-gutter-sm shrink-0">
                    <button
                      type="button"
                      onClick={() => setShowRebalance((prev) => !prev)}
                      className="px-gutter-md py-gutter-xs rounded bg-surface-container-high border border-outline-variant text-on-surface font-label text-label-sm hover:border-primary/60"
                    >
                      {showRebalance ? 'Hide Adjust' : 'Adjust Schedule'}
                    </button>
                    <button
                      type="button"
                      onClick={() => activePlan && handleDeletePlan(activePlan)}
                      className="px-gutter-md py-gutter-xs rounded bg-surface-container-low border border-outline-variant text-error font-label text-label-sm hover:border-error/40"
                    >
                      Delete Plan
                    </button>
                  </div>
                </div>

                {/* Rebalance Form */}
                {showRebalance && activePlan && (
                  <div className="rounded-md bg-surface-container-low border border-outline-variant p-gutter-md flex flex-col gap-gutter-md">
                    <div className="grid grid-cols-1 md:grid-cols-3 gap-gutter-md">
                      <div className="flex flex-col gap-gutter-xs">
                        <label htmlFor="reb-daily" className="font-label text-label-sm text-on-surface-variant">
                          Updated Daily Minutes
                        </label>
                        <input
                          id="reb-daily"
                          type="number"
                          min={15}
                          max={480}
                          step={15}
                          value={rebalanceDaily}
                          onChange={(e) => setRebalanceDaily(e.target.value)}
                          className="rounded bg-surface-container border border-outline-variant px-gutter-sm py-gutter-xs text-body-sm text-on-surface"
                        />
                      </div>
                      <div className="flex flex-col gap-gutter-xs">
                        <label htmlFor="reb-target" className="font-label text-label-sm text-on-surface-variant">
                          Updated Target Date
                        </label>
                        <input
                          id="reb-target"
                          type="date"
                          min={todayIso()}
                          value={rebalanceTarget}
                          onChange={(e) => setRebalanceTarget(e.target.value)}
                          className="rounded bg-surface-container border border-outline-variant px-gutter-sm py-gutter-xs text-body-sm text-on-surface"
                        />
                      </div>
                      <div className="flex flex-col gap-gutter-xs">
                        <span className="font-label text-label-sm text-on-surface-variant">Study Days</span>
                        <div className="flex flex-wrap gap-gutter-xs">
                          {DAY_OPTIONS.map((d) => {
                            const active = rebalanceDays.includes(d);
                            return (
                              <button
                                key={d}
                                type="button"
                                onClick={() => toggleDayInList(d, rebalanceDays, setRebalanceDays)}
                                className={`px-gutter-xs py-0.5 rounded font-mono text-mono-sm border ${
                                  active
                                    ? 'bg-primary-container border-primary/50 text-on-primary-container'
                                    : 'bg-surface-container border-outline-variant text-on-surface-variant'
                                }`}
                              >
                                {d}
                              </button>
                            );
                          })}
                        </div>
                      </div>
                    </div>
                    <div className="flex items-center justify-end gap-gutter-sm">
                      <button
                        type="button"
                        disabled={rebalancing}
                        onClick={() => handleRebalance(false)}
                        className="px-gutter-md py-gutter-xs rounded bg-primary text-on-primary font-label text-label-sm hover:bg-highlight disabled:opacity-50"
                      >
                        {rebalancing ? 'Rebalancing...' : 'Apply Adjusted Schedule'}
                      </button>
                    </div>
                  </div>
                )}

                {/* Timeline View Tabs & Status Filter */}
                <div className="flex flex-wrap items-center justify-between gap-gutter-md border-b border-outline-variant pb-gutter-sm">
                  <div role="tablist" className="flex items-center gap-gutter-lg">
                    <button
                      role="tab"
                      aria-selected={viewMode === 'daily'}
                      type="button"
                      onClick={() => setViewMode('daily')}
                      className={`font-label text-label-md pb-gutter-sm -mb-[9px] ${
                        viewMode === 'daily'
                          ? 'text-on-surface border-b-2 border-primary'
                          : 'text-on-surface-variant hover:text-on-surface'
                      }`}
                    >
                      Daily View
                    </button>
                    <button
                      role="tab"
                      aria-selected={viewMode === 'weekly'}
                      type="button"
                      onClick={() => setViewMode('weekly')}
                      className={`font-label text-label-md pb-gutter-sm -mb-[9px] ${
                        viewMode === 'weekly'
                          ? 'text-on-surface border-b-2 border-primary'
                          : 'text-on-surface-variant hover:text-on-surface'
                      }`}
                    >
                      Weekly View &amp; Milestones
                    </button>
                  </div>

                  <select
                    aria-label="Filter sessions"
                    value={statusFilter}
                    onChange={(e) => setStatusFilter(e.target.value)}
                    className="bg-surface-container-low border border-outline-variant rounded-sm px-gutter-sm py-gutter-xs font-label text-label-sm text-on-surface-variant"
                  >
                    <option value="all">All Sessions</option>
                    <option value="UPCOMING">Upcoming</option>
                    <option value="MISSED">Missed</option>
                    <option value="COMPLETED">Completed</option>
                    <option value="SKIPPED">Skipped</option>
                  </select>
                </div>

                {/* Timeline List */}
                {activeSessions.length === 0 ? (
                  <p className="font-body text-body-md text-on-surface-variant py-gutter-lg">
                    No sessions match the selected filter.
                  </p>
                ) : viewMode === 'daily' ? (
                  <div className="flex flex-col gap-gutter-lg">
                    {groupedByDate.map(([dateStr, daySessions]) => (
                      <div key={dateStr} className="flex flex-col gap-gutter-sm">
                        <div className="flex items-center gap-gutter-sm">
                          <span className="font-mono text-mono-md text-primary tabular-nums">
                            {dateStr === todayIso() ? `${dateStr} (Today)` : dateStr}
                          </span>
                          <span className="font-mono text-mono-sm text-on-surface-variant">
                            • {daySessions.reduce((sum, s) => sum + (s.estimatedMinutes || 0), 0)}m planned
                          </span>
                        </div>
                        <div className="flex flex-col gap-gutter-sm pl-gutter-md border-l-2 border-outline-variant">
                          {daySessions.map((session) => (
                            <SessionRow
                              key={session.id}
                              session={session}
                              busy={busySessionId === session.id}
                              actualMins={actualMinsBySession[session.id] || ''}
                              onActualMinsChange={(val) =>
                                setActualMinsBySession((prev) => ({ ...prev, [session.id]: val }))
                              }
                              rescheduling={rescheduleTargetId === session.id}
                              rescheduleDate={rescheduleDate}
                              onRescheduleDateChange={setRescheduleDate}
                              onStartReschedule={() => {
                                setRescheduleTargetId(session.id);
                                setRescheduleDate(todayIso());
                              }}
                              onCancelReschedule={() => setRescheduleTargetId(null)}
                              onConfirmReschedule={() => handleRescheduleSession(session)}
                              onComplete={() => handleCompleteSession(session)}
                              onSkip={() => handleSkipSession(session)}
                              onWatch={() => openSessionCourse(session)}
                            />
                          ))}
                        </div>
                      </div>
                    ))}
                  </div>
                ) : (
                  <div className="flex flex-col gap-gutter-xl">
                    {groupedByWeek.map(([weekNum, weekSessions]) => {
                      const milestone = activeMilestonesByWeek.get(weekNum);
                      return (
                        <div
                          key={weekNum}
                          className="rounded-md bg-surface-container-low border border-outline-variant p-gutter-lg flex flex-col gap-gutter-md"
                        >
                          <div className="flex flex-wrap items-center justify-between gap-gutter-md border-b border-outline-variant pb-gutter-sm">
                            <div>
                              <h4 className="font-headline text-headline-sm text-on-surface">
                                Week {weekNum}
                              </h4>
                              {milestone && (
                                <p className="font-body text-body-sm text-on-surface-variant">
                                  Milestone ({milestone.targetDate}): {milestone.description}
                                </p>
                              )}
                            </div>
                            {milestone && (
                              <span
                                className={`px-gutter-sm py-gutter-xs rounded border font-mono text-mono-sm ${
                                  milestone.completed
                                    ? 'bg-success-container text-on-success-container border-success/40'
                                    : 'bg-surface-container text-on-surface-variant border-outline-variant'
                                }`}
                              >
                                {milestone.completed ? 'Milestone Completed' : 'Milestone Pending'}
                              </span>
                            )}
                          </div>

                          <div className="flex flex-col gap-gutter-sm">
                            {weekSessions.map((session) => (
                              <SessionRow
                                key={session.id}
                                session={session}
                                busy={busySessionId === session.id}
                                actualMins={actualMinsBySession[session.id] || ''}
                                onActualMinsChange={(val) =>
                                  setActualMinsBySession((prev) => ({ ...prev, [session.id]: val }))
                                }
                                rescheduling={rescheduleTargetId === session.id}
                                rescheduleDate={rescheduleDate}
                                onRescheduleDateChange={setRescheduleDate}
                                onStartReschedule={() => {
                                  setRescheduleTargetId(session.id);
                                  setRescheduleDate(todayIso());
                                }}
                                onCancelReschedule={() => setRescheduleTargetId(null)}
                                onConfirmReschedule={() => handleRescheduleSession(session)}
                                onComplete={() => handleCompleteSession(session)}
                                onSkip={() => handleSkipSession(session)}
                                onWatch={() => openSessionCourse(session)}
                              />
                            ))}
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </section>
            )}
          </>
        )}
      </main>
    </AppShell>
  );
}

function SessionRow({
  session,
  busy,
  actualMins,
  onActualMinsChange,
  rescheduling,
  rescheduleDate,
  onRescheduleDateChange,
  onStartReschedule,
  onCancelReschedule,
  onConfirmReschedule,
  onComplete,
  onSkip,
  onWatch,
}) {
  return (
    <div className="rounded-md bg-surface-container border border-outline-variant p-gutter-md flex flex-col gap-gutter-sm">
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-gutter-md">
        <div className="flex flex-col gap-gutter-xs min-w-0">
          <div className="flex flex-wrap items-center gap-gutter-sm">
            <span className={`px-gutter-sm py-0.5 rounded border font-mono text-mono-sm ${statusStyles(session.status)}`}>
              {session.status}
            </span>
            <span className="font-mono text-mono-sm text-secondary">
              {session.sessionType === 'REVISION' ? 'Revision' : session.partLabel || 'Study Block'}
            </span>
            <span className="font-mono text-mono-sm text-on-surface-variant tabular-nums">
              {session.scheduledDate} • {session.estimatedMinutes}m{session.durationEstimated ? ' (est.)' : ''}
              {session.status === 'COMPLETED' && session.actualMinutes
                ? ` • Actual: ${session.actualMinutes}m`
                : ''}
            </span>
          </div>

          <h4 className="font-title text-title-md text-on-surface">{session.title}</h4>
          {session.focusTopic && (
            <p className="font-body text-body-sm text-on-surface-variant">{session.focusTopic}</p>
          )}
        </div>

        <div className="flex flex-wrap items-center gap-gutter-sm shrink-0">
          {session.videoId && (
            <button
              type="button"
              onClick={onWatch}
              className="px-gutter-sm py-gutter-xs rounded bg-surface-container-high border border-outline-variant text-on-surface font-label text-label-sm hover:border-primary/60"
            >
              Watch
            </button>
          )}

          {session.status !== 'COMPLETED' && (
            <>
              <input
                type="number"
                min={1}
                max={720}
                placeholder="min"
                aria-label={`Actual minutes for ${session.title}`}
                value={actualMins}
                onChange={(e) => onActualMinsChange(e.target.value)}
                className="w-16 rounded bg-surface-container-low border border-outline-variant px-gutter-xs py-gutter-xs text-mono-sm text-on-surface"
              />
              <button
                type="button"
                disabled={busy}
                onClick={onComplete}
                className="px-gutter-sm py-gutter-xs rounded bg-primary text-on-primary font-label text-label-sm hover:bg-highlight disabled:opacity-50"
              >
                Complete
              </button>
              <button
                type="button"
                disabled={busy}
                onClick={onStartReschedule}
                className="px-gutter-sm py-gutter-xs rounded bg-surface-container-high border border-outline-variant text-on-surface font-label text-label-sm hover:border-primary/60"
              >
                Reschedule
              </button>
              {session.status !== 'SKIPPED' && (
                <button
                  type="button"
                  disabled={busy}
                  onClick={onSkip}
                  className="px-gutter-sm py-gutter-xs rounded bg-surface-container-low border border-outline-variant text-on-surface-variant font-label text-label-sm hover:text-on-surface"
                >
                  Skip
                </button>
              )}
            </>
          )}
        </div>
      </div>

      {rescheduling && (
        <div className="flex flex-wrap items-center gap-gutter-sm pt-gutter-xs border-t border-outline-variant">
          <input
            type="date"
            min={todayIso()}
            value={rescheduleDate}
            onChange={(e) => onRescheduleDateChange(e.target.value)}
            aria-label="New session date"
            className="rounded bg-surface-container-low border border-outline-variant px-gutter-sm py-gutter-xs text-body-sm text-on-surface"
          />
          <button
            type="button"
            disabled={busy}
            onClick={onConfirmReschedule}
            className="px-gutter-sm py-gutter-xs rounded bg-primary text-on-primary font-label text-label-sm"
          >
            Save Date
          </button>
          <button
            type="button"
            onClick={onCancelReschedule}
            className="px-gutter-sm py-gutter-xs rounded bg-surface-container-high text-on-surface-variant font-label text-label-sm"
          >
            Cancel
          </button>
        </div>
      )}
    </div>
  );
}
