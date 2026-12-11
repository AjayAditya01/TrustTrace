import React, { useState, useEffect, useMemo, useCallback } from 'react';
import AppShell from '../components/AppShell';
import CourseCard from '../components/CourseCard';
import { HOME_COURSES, CATEGORIES } from '../utils/dummyData';
import { formatViews, formatDuration } from '../utils/formatters';
import { searchApi } from '../api/searchApi';
import { recommendationApi } from '../api/recommendationApi';
import { useAuth } from '../hooks/useAuth';

const GOALS = [
  { id: 'all', label: 'All Goals' },
  { id: 'placements', label: 'Placements & Interviews' },
  { id: 'exams', label: 'University Exams' },
  { id: 'projects', label: 'Capstone Projects' },
];

const LANGUAGES = [
  { code: 'en', label: 'English' },
  { code: 'hi', label: 'Hindi' },
  { code: 'kn', label: 'Kannada' },
  { code: 'te', label: 'Telugu' },
  { code: 'ta', label: 'Tamil' },
];

const DURATIONS = [
  { id: 'all', label: 'Any Duration' },
  { id: 'short', label: 'Under 30 min' },
  { id: 'medium', label: '30m – 2h' },
  { id: 'long', label: '2h+' },
];

const POPULAR_PROMPTS = ['Python', 'DSA', 'Spring Boot', 'React', 'Distributed Systems', 'RAG Agents'];

function matchesDuration(course, durationFilter) {
  if (durationFilter === 'all') return true;
  const secs = course.durationSeconds || 0;
  if (durationFilter === 'short') return secs > 0 && secs < 1800;
  if (durationFilter === 'medium') return secs >= 1800 && secs <= 7200;
  if (durationFilter === 'long') return secs > 7200;
  return true;
}

export default function Discover({
  initialQuery = '',
  onNavigate,
  onSearchQueryChange,
  onWatchCourse,
  onSaveCourse,
  onAddToPlan,
  onAuthClick,
}) {
  const { isAuthenticated } = useAuth();
  const [inputQuery, setInputQuery] = useState(initialQuery);
  const [activeQuery, setActiveQuery] = useState(initialQuery);

  const [selectedCategory, setSelectedCategory] = useState('all');
  const [level, setLevel] = useState('All');
  const [goal, setGoal] = useState('all');
  const [lang, setLang] = useState('en');
  const [durationFilter, setDurationFilter] = useState('all');
  const [sortBy, setSortBy] = useState('relevance');

  const [apiResults, setApiResults] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [validationError, setValidationError] = useState('');

  // Personalized recommendations state (for authenticated users)
  const [recData, setRecData] = useState(null);
  const [loadingRecs, setLoadingRecs] = useState(false);
  const [recError, setRecError] = useState('');

  useEffect(() => {
    setInputQuery(initialQuery);
    setActiveQuery(initialQuery);
  }, [initialQuery]);

  const loadRecommendations = useCallback(async (forceRefresh = false) => {
    setLoadingRecs(true);
    setRecError('');
    try {
      const data = await recommendationApi.getRecommendations(forceRefresh);
      setRecData(data);
    } catch (err) {
      setRecError(err.response?.data?.message || 'Could not load personalized recommendations.');
    } finally {
      setLoadingRecs(false);
    }
  }, []);

  useEffect(() => {
    if (isAuthenticated && !activeQuery.trim()) {
      loadRecommendations(false);
    } else if (!isAuthenticated) {
      setRecData(null);
      setRecError('');
    }
  }, [isAuthenticated, activeQuery, loadRecommendations]);

  const fetchSearchResults = useCallback(async (q, lvl, g, languageCode) => {
    setLoading(true);
    setError('');
    try {
      const apiLevel = lvl === 'All' ? 'All' : lvl;
      const effectiveQuery = g !== 'all' ? `${q} ${g}` : q;
      const data = await searchApi.search(effectiveQuery, apiLevel, languageCode);
      setApiResults(Array.isArray(data) ? data : []);
    } catch (err) {
      const msg = err.response?.data?.message || err.message || 'Network Error';
      setError(`Could not load course recommendations (${msg}).`);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (!activeQuery.trim()) {
      setApiResults([]);
      setError('');
      return;
    }
    fetchSearchResults(activeQuery, level, goal, lang);
  }, [activeQuery, level, goal, lang, fetchSearchResults]);

  const handleSubmit = (e) => {
    e.preventDefault();
    const trimmed = inputQuery.trim();
    if (!trimmed) {
      setValidationError('Please enter a topic or course keyword to search.');
      return;
    }
    if (trimmed.length > 200) {
      setValidationError('Search query must be 200 characters or fewer.');
      return;
    }
    setValidationError('');
    setActiveQuery(trimmed);
    if (onSearchQueryChange) onSearchQueryChange(trimmed);
  };

  const handleQuickPrompt = (topic) => {
    setValidationError('');
    setInputQuery(topic);
    setActiveQuery(topic);
    if (onSearchQueryChange) onSearchQueryChange(topic);
  };

  const handleClearSearch = () => {
    setValidationError('');
    setInputQuery('');
    setActiveQuery('');
    setApiResults([]);
    setError('');
    if (onSearchQueryChange) onSearchQueryChange('');
  };

  const handleWatchProtected = (course) => {
    if (activeQuery && !isAuthenticated) {
      onAuthClick?.('login');
      return;
    }
    onWatchCourse?.(course);
  };

  const curatedCourses = useMemo(() => {
    let list =
      selectedCategory === 'all'
        ? [...HOME_COURSES]
        : HOME_COURSES.filter((c) => c.category === selectedCategory);

    if (level !== 'All') {
      list = list.filter((c) => c.level?.toLowerCase() === level.toLowerCase());
    }

    if (durationFilter !== 'all') {
      list = list.filter((c) => matchesDuration(c, durationFilter));
    }

    if (sortBy === 'views') {
      list.sort((a, b) => (b.views || 0) - (a.views || 0));
    } else if (sortBy === 'duration') {
      list.sort((a, b) => (a.durationSeconds || 0) - (b.durationSeconds || 0));
    }
    return list;
  }, [selectedCategory, level, durationFilter, sortBy]);

  const sortedApiResults = useMemo(() => {
    let list = [...apiResults];
    if (durationFilter !== 'all') {
      list = list.filter((c) => matchesDuration(c, durationFilter));
    }
    if (sortBy === 'views') {
      list.sort((a, b) => (b.views || 0) - (a.views || 0));
    } else if (sortBy === 'duration') {
      list.sort((a, b) => (a.durationSeconds || 0) - (b.durationSeconds || 0));
    }
    return list;
  }, [apiResults, durationFilter, sortBy]);

  const isSearchMode = Boolean(activeQuery.trim());
  const usedHeuristicFallback =
    isSearchMode &&
    sortedApiResults.length > 0 &&
    sortedApiResults.some((c) => c.aiGenerated === false);

  const spotlightCourse = isSearchMode
    ? sortedApiResults[0]
    : curatedCourses[0] || null;
  const gridCourses = isSearchMode
    ? sortedApiResults.slice(1)
    : curatedCourses.slice(1);

  return (
    <AppShell
      activeView="discover"
      pageTitle="Discover Courses"
      searchPlaceholder="Search courses, creators, or notes..."
      onNavigate={onNavigate}
      onSearch={handleQuickPrompt}
      onAuthClick={onAuthClick}
    >
      <main className="flex-1 px-gutter-lg lg:px-gutter-xl py-gutter-xl max-w-[1360px] w-full mx-auto flex flex-col gap-section">
        {/* Command Search & Unobtrusive Filter Bar */}
        <section className="flex flex-col gap-gutter-lg">
          <div className="flex flex-col lg:flex-row lg:items-end justify-between gap-gutter-md">
            <div>
              <h2 className="font-headline text-headline-lg text-on-surface">
                {isSearchMode ? `Curated results for "${activeQuery}"` : 'Curated YouTube courses'}
              </h2>
              <p className="font-body text-body-md text-on-surface-variant pt-gutter-xs">
                Search by concept, skill level, or learning goal. Ranked by instructional depth.
              </p>
            </div>
            {isSearchMode && (
              <button
                type="button"
                onClick={handleClearSearch}
                className="self-start lg:self-auto inline-flex items-center gap-gutter-xs font-label text-label-md text-on-surface-variant hover:text-primary transition-colors duration-state-change"
              >
                <span className="material-symbols-outlined text-title-md" aria-hidden="true">arrow_back</span>
                <span>Back to curated catalog</span>
              </button>
            )}
          </div>

          {/* Raycast-inspired Search Bar */}
          <form
            role="search"
            onSubmit={handleSubmit}
            className="flex items-center gap-gutter-sm bg-surface-container border border-outline-variant rounded-md px-gutter-md py-gutter-sm focus-within:border-primary transition-colors duration-state-change"
          >
            <span className="material-symbols-outlined text-title-lg text-primary" aria-hidden="true">
              auto_awesome
            </span>
            <input
              type="search"
              aria-label="Ask TrustTrace AI to find a course"
              placeholder="Describe what you want to learn — e.g. 'distributed consensus or RAG pipelines'"
              value={inputQuery}
              onChange={(e) => {
                setInputQuery(e.target.value);
                if (validationError) setValidationError('');
              }}
              className="w-full bg-transparent border-none p-0 text-body-md text-on-surface placeholder:text-on-surface-variant focus:outline-none focus:ring-0"
            />
            <button
              type="submit"
              className="px-gutter-md py-gutter-xs rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight transition-colors duration-state-change shrink-0"
            >
              Search
            </button>
          </form>

          {validationError && (
            <p className="font-body text-body-sm text-error">{validationError}</p>
          )}

          {/* Quick Prompt Chips */}
          <div className="flex flex-wrap items-center gap-gutter-sm">
            <span className="font-label text-label-sm text-on-surface-variant">Popular topics:</span>
            {POPULAR_PROMPTS.map((topic) => (
              <button
                key={topic}
                type="button"
                onClick={() => handleQuickPrompt(topic)}
                className={`px-gutter-md py-gutter-xs rounded-full border font-label text-label-sm transition-colors duration-state-change ${
                  activeQuery.toLowerCase() === topic.toLowerCase()
                    ? 'bg-primary-container border-primary/50 text-on-primary-container'
                    : 'bg-surface-container border-outline-variant text-on-surface-variant hover:text-on-surface hover:border-outline'
                }`}
              >
                {topic}
              </button>
            ))}
          </div>

          {/* Clean Underline Category Tabs & Compact Controls */}
          <div className="flex flex-wrap items-center justify-between gap-gutter-md border-b border-outline-variant pb-gutter-sm">
            <div className="flex flex-wrap items-center gap-gutter-lg" role="group" aria-label="Course categories">
              {CATEGORIES.map((cat) => {
                const isSelected = !isSearchMode && selectedCategory === cat.id;
                return (
                  <button
                    key={cat.id}
                    type="button"
                    aria-pressed={isSelected}
                    onClick={() => {
                      if (isSearchMode) handleClearSearch();
                      setSelectedCategory(cat.id);
                    }}
                    className={`font-label text-label-md pb-gutter-sm -mb-[9px] transition-colors duration-state-change ${
                      isSelected
                        ? 'text-on-surface border-b-2 border-primary'
                        : 'text-on-surface-variant hover:text-on-surface'
                    }`}
                  >
                    {cat.label}
                  </button>
                );
              })}
            </div>

            <div className="flex flex-wrap items-center gap-gutter-md">
              <select
                aria-label="Difficulty"
                value={level}
                onChange={(e) => setLevel(e.target.value)}
                className="bg-surface-container-low border border-outline-variant rounded-sm px-gutter-sm py-gutter-xs font-label text-label-sm text-on-surface-variant focus:border-primary focus:outline-none cursor-pointer"
              >
                <option value="All">All Levels</option>
                <option value="Beginner">Beginner</option>
                <option value="Intermediate">Intermediate</option>
                <option value="Advanced">Advanced</option>
              </select>

              <select
                aria-label="Duration"
                value={durationFilter}
                onChange={(e) => setDurationFilter(e.target.value)}
                className="bg-surface-container-low border border-outline-variant rounded-sm px-gutter-sm py-gutter-xs font-label text-label-sm text-on-surface-variant focus:border-primary focus:outline-none cursor-pointer"
              >
                {DURATIONS.map((d) => (
                  <option key={d.id} value={d.id}>
                    {d.label}
                  </option>
                ))}
              </select>

              {isSearchMode && (
                <>
                  <select
                    aria-label="Learning goal"
                    value={goal}
                    onChange={(e) => setGoal(e.target.value)}
                    className="bg-surface-container-low border border-outline-variant rounded-sm px-gutter-sm py-gutter-xs font-label text-label-sm text-on-surface-variant focus:border-primary focus:outline-none cursor-pointer"
                  >
                    {GOALS.map((g) => (
                      <option key={g.id} value={g.id}>
                        {g.label}
                      </option>
                    ))}
                  </select>

                  <select
                    aria-label="Course language"
                    value={lang}
                    onChange={(e) => setLang(e.target.value)}
                    className="bg-surface-container-low border border-outline-variant rounded-sm px-gutter-sm py-gutter-xs font-label text-label-sm text-on-surface-variant focus:border-primary focus:outline-none cursor-pointer"
                  >
                    {LANGUAGES.map((l) => (
                      <option key={l.code} value={l.code}>
                        {l.label}
                      </option>
                    ))}
                  </select>
                </>
              )}

              <select
                aria-label="Sort by"
                value={sortBy}
                onChange={(e) => setSortBy(e.target.value)}
                className="bg-surface-container-low border border-outline-variant rounded-sm px-gutter-sm py-gutter-xs font-label text-label-sm text-on-surface-variant focus:border-primary focus:outline-none cursor-pointer"
              >
                <option value="relevance">Sort: AI Relevance</option>
                <option value="views">Sort: Most Viewed</option>
                <option value="duration">Sort: Shortest First</option>
              </select>
            </div>
          </div>
        </section>

        {/* Personalized Recommendations Shelves (when authenticated and browsing) */}
        {!isSearchMode && isAuthenticated && (
          <section aria-labelledby="personalized-recs-heading" className="flex flex-col gap-gutter-lg pb-gutter-lg border-b border-outline-variant">
            <div className="flex flex-wrap items-center justify-between gap-gutter-md">
              <div>
                <h2 id="personalized-recs-heading" className="font-headline text-headline-md text-on-surface">
                  Personalized for Your Learning Path
                </h2>
                {recData?.profileSummary && (
                  <p className="font-mono text-mono-sm text-on-surface-variant pt-gutter-xs">
                    {recData.profileSummary}
                  </p>
                )}
              </div>
              <div className="flex items-center gap-gutter-sm">
                <button
                  type="button"
                  onClick={() => onNavigate?.('profile')}
                  className="px-gutter-sm py-gutter-xs rounded bg-surface-container border border-outline-variant font-label text-label-sm text-on-surface-variant hover:text-on-surface"
                >
                  Edit Goals
                </button>
                <button
                  type="button"
                  disabled={loadingRecs}
                  onClick={() => loadRecommendations(true)}
                  className="px-gutter-sm py-gutter-xs rounded bg-surface-container border border-outline-variant font-label text-label-sm text-primary hover:border-primary/60 disabled:opacity-50"
                >
                  {loadingRecs ? 'Refreshing...' : 'Refresh Picks'}
                </button>
              </div>
            </div>

            {recData?.fallbackReason && (
              <div className="rounded bg-surface-container border border-warning/30 px-gutter-md py-gutter-sm font-body text-body-sm text-warning">
                {recData.fallbackReason}
              </div>
            )}

            {recData?.adaptationSummary && (
              <div className="rounded bg-surface-container border border-outline-variant px-gutter-md py-gutter-sm font-mono text-mono-sm text-secondary">
                {recData.adaptationSummary}
              </div>
            )}

            {recError ? (
              <div className="rounded bg-error/10 border border-error/30 px-gutter-md py-gutter-sm text-error font-body text-body-sm flex items-center justify-between">
                <span>{recError}</span>
                <button type="button" onClick={() => loadRecommendations(true)} className="underline font-label text-label-sm">
                  Retry
                </button>
              </div>
            ) : loadingRecs && !recData ? (
              <p className="font-body text-body-sm text-on-surface-variant">
                Personalizing course suggestions from your profile and progress...
              </p>
            ) : !recData?.categories?.length ? (
              <p className="font-body text-body-sm text-on-surface-variant">
                Update your learning interests in Profile or watch a course to unlock personalized categories.
              </p>
            ) : (
              <div className="flex flex-col gap-gutter-xl">
                {recData.categories.map((cat) => (
                  <div key={cat.id} className="flex flex-col gap-gutter-md">
                    <div>
                      <h3 className="font-headline text-headline-sm text-on-surface">{cat.title}</h3>
                      {cat.subtitle && (
                        <p className="font-body text-body-sm text-on-surface-variant">{cat.subtitle}</p>
                      )}
                    </div>
                    <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-gutter-lg">
                      {cat.courses.map((course) => (
                        <div
                          key={`${cat.id}-${course.videoId}`}
                          className="rounded-md bg-surface-container border border-outline-variant p-gutter-md flex flex-col justify-between gap-gutter-md"
                        >
                          <div className="flex flex-col gap-gutter-sm">
                            <CourseCard
                              course={{
                                ...course,
                                aiReason: course.whyRecommended,
                              }}
                              badgeText={course.supportsGoal || course.level}
                              badgeTone={course.aiGenerated ? 'success' : 'secondary'}
                              onWatch={handleWatchProtected}
                              onSave={onSaveCourse}
                            />
                            {course.prerequisites && (
                              <p className="font-mono text-mono-sm text-on-surface-variant">
                                Prereq: {course.prerequisites}
                              </p>
                            )}
                            {course.estimatedMinutes && (
                              <p className="font-mono text-mono-sm text-secondary">
                                Est. time: ~{course.estimatedMinutes}m{course.durationEstimated ? ' (est.)' : ''}
                              </p>
                            )}
                          </div>
                          {onAddToPlan && (
                            <button
                              type="button"
                              onClick={() => onAddToPlan(course)}
                              className="w-full py-gutter-xs rounded bg-surface-container-high border border-outline-variant text-on-surface font-label text-label-sm hover:border-primary/60 hover:text-primary transition-colors duration-state-change"
                            >
                              + Add to Study Plan
                            </button>
                          )}
                        </div>
                      ))}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </section>
        )}

        {usedHeuristicFallback && !loading && !error && (
          <div className="rounded-md bg-surface-container border border-warning/30 px-gutter-md py-gutter-sm font-body text-body-sm text-warning">
            Groq AI ranking was unavailable for this search. Results are transparently ranked by YouTube relevance and view count.
          </div>
        )}

        {/* Loading / Error States */}
        {loading ? (
          <div className="py-16 flex flex-col items-center justify-center gap-gutter-md text-center">
            <div className="w-8 h-8 rounded-full border-2 border-outline-variant border-t-primary animate-spin" />
            <p className="font-body text-body-md text-on-surface-variant">
              Searching YouTube &amp; ranking top courses with AI...
            </p>
          </div>
        ) : error ? (
          <div className="rounded-md bg-surface-container border border-error/30 p-gutter-lg flex flex-col sm:flex-row sm:items-center justify-between gap-gutter-md">
            <div className="flex items-center gap-gutter-sm text-error">
              <span className="material-symbols-outlined text-title-lg" aria-hidden="true">error</span>
              <p className="font-body text-body-md">{error}</p>
            </div>
            <div className="flex items-center gap-gutter-sm">
              <button
                type="button"
                onClick={() => fetchSearchResults(activeQuery, level, goal, lang)}
                className="px-gutter-md py-gutter-xs rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight"
              >
                Retry
              </button>
              <button
                type="button"
                onClick={handleClearSearch}
                className="px-gutter-md py-gutter-xs rounded bg-surface-container-high border border-outline-variant text-on-surface font-label text-label-md"
              >
                Browse Catalog
              </button>
            </div>
          </div>
        ) : !spotlightCourse ? (
          <div className="py-16 text-center flex flex-col items-center gap-gutter-sm">
            <p className="font-headline text-headline-sm text-on-surface">No courses match these filters</p>
            <p className="font-body text-body-md text-on-surface-variant">
              Try switching difficulty, duration, or clearing your search query.
            </p>
          </div>
        ) : (
          <>
            {/* Asymmetric Editorial Spotlight */}
            <section
              aria-label="Featured course"
              className="grid grid-cols-1 lg:grid-cols-12 gap-gutter-xl items-center pb-gutter-xl border-b border-outline-variant"
            >
              <div
                onClick={() => handleWatchProtected(spotlightCourse)}
                role="button"
                tabIndex={0}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') handleWatchProtected(spotlightCourse);
                }}
                className="lg:col-span-7 group relative aspect-video rounded-md overflow-hidden bg-surface-container border border-outline-variant cursor-pointer"
              >
                <img
                  src={spotlightCourse.thumbnailUrl}
                  alt={spotlightCourse.title}
                  className="w-full h-full object-cover transition-transform duration-surface-enter ease-surface-enter group-hover:scale-[1.02]"
                />
                {spotlightCourse.durationSeconds ? (
                  <span className="absolute bottom-gutter-md right-gutter-md px-gutter-sm py-gutter-xs rounded-sm bg-surface/90 text-on-surface font-mono text-mono-sm tabular-nums">
                    {formatDuration(spotlightCourse.durationSeconds)}
                  </span>
                ) : null}
              </div>

              <div className="lg:col-span-5 flex flex-col gap-gutter-md">
                <div className="flex items-center gap-gutter-sm">
                  <span className="font-mono text-mono-sm text-secondary">
                    {isSearchMode
                      ? spotlightCourse.aiGenerated === false
                        ? '#1 YouTube Top Pick'
                        : '#1 AI Top Pick'
                      : 'Curated Spotlight'}
                  </span>
                  {spotlightCourse.level && (
                    <span className="font-mono text-mono-sm text-on-surface-variant">
                      • {spotlightCourse.level}
                    </span>
                  )}
                </div>

                <h2 className="font-headline text-headline-lg text-on-surface text-balance">
                  {spotlightCourse.title}
                </h2>

                <p className="font-body text-body-md text-on-surface-variant text-pretty">
                  {spotlightCourse.channelTitle}
                  {spotlightCourse.views ? (
                    <>
                      {' '}
                      • <span className="font-mono text-mono-sm tabular-nums">{formatViews(spotlightCourse.views)}</span>
                    </>
                  ) : null}
                  {spotlightCourse.aiReason ? `. ${spotlightCourse.aiReason}` : ''}
                </p>

                <div className="flex flex-wrap items-center gap-gutter-sm pt-gutter-xs">
                  <button
                    type="button"
                    onClick={() => handleWatchProtected(spotlightCourse)}
                    className="inline-flex items-center gap-gutter-xs px-gutter-md py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight transition-colors duration-state-change"
                  >
                    Watch Course
                  </button>
                  <button
                    type="button"
                    onClick={() => onSaveCourse?.(spotlightCourse)}
                    className="inline-flex items-center gap-gutter-xs px-gutter-md py-gutter-sm rounded bg-surface-container text-on-surface border border-outline-variant font-label text-label-md hover:bg-surface-container-high transition-colors duration-state-change"
                  >
                    Save to Playlist
                  </button>
                  {onAddToPlan && (
                    <button
                      type="button"
                      onClick={() => onAddToPlan(spotlightCourse)}
                      className="inline-flex items-center gap-gutter-xs px-gutter-md py-gutter-sm rounded bg-surface-container text-secondary border border-outline-variant font-label text-label-md hover:border-primary/60 transition-colors duration-state-change"
                    >
                      + Plan
                    </button>
                  )}
                </div>
              </div>
            </section>

            {/* Borderless Streaming-Style Course Grid */}
            {gridCourses.length > 0 && (
              <section aria-labelledby="results-heading" className="flex flex-col gap-gutter-lg">
                <div className="flex items-center justify-between">
                  <h2 id="results-heading" className="font-headline text-headline-sm text-on-surface">
                    {isSearchMode ? 'More YouTube courses' : 'Recommended for your track'}
                  </h2>
                  <span className="font-mono text-mono-sm text-on-surface-variant tabular-nums">
                    {gridCourses.length} courses
                  </span>
                </div>

                <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-x-gutter-lg gap-y-gutter-xl items-start">
                  {gridCourses.map((course, idx) => (
                    <div key={course.id || course.videoId || idx} className="flex flex-col gap-gutter-xs">
                      <CourseCard
                        course={course}
                        badgeText={isSearchMode ? `#${idx + 2} Ranked` : course.level}
                        badgeTone={course.level === 'Beginner' ? 'success' : 'secondary'}
                        onWatch={handleWatchProtected}
                        onSave={onSaveCourse}
                      />
                      {onAddToPlan && (
                        <button
                          type="button"
                          onClick={() => onAddToPlan(course)}
                          className="self-start font-label text-label-sm text-secondary hover:text-primary"
                        >
                          + Add to Study Plan
                        </button>
                      )}
                    </div>
                  ))}
                </div>
              </section>
            )}
          </>
        )}
      </main>
    </AppShell>
  );
}
