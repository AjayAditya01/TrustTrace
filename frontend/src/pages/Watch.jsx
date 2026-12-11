import React, { useState, useEffect } from 'react';
import AppShell from '../components/AppShell';
import { HOME_COURSES } from '../utils/dummyData';
import { formatViews, formatDuration } from '../utils/formatters';
import { historyApi } from '../api/historyApi';
import { profileApi } from '../api/profileApi';
import { aiApi } from '../api/aiApi';
import { useAuth } from '../hooks/useAuth';

function parseTimestampToSeconds(ts) {
  const parts = ts.split(':').map((p) => Number(p));
  if (parts.some((n) => Number.isNaN(n))) return 0;
  if (parts.length === 2) return parts[0] * 60 + parts[1];
  if (parts.length === 3) return parts[0] * 3600 + parts[1] * 60 + parts[2];
  return 0;
}

export default function Watch({
  course,
  onBack,
  onSave,
  onNavigate,
  onWatchCourse,
  onOpenAssistant,
  onAuthClick,
}) {
  const { isAuthenticated } = useAuth();
  const [activeTab, setActiveTab] = useState('ai');
  const [notes, setNotes] = useState('');
  const [quickNote, setQuickNote] = useState('');
  const [loadingNotes, setLoadingNotes] = useState(false);
  const [savingNote, setSavingNote] = useState(false);
  const [noteStatus, setNoteStatus] = useState('');
  const [noteError, setNoteError] = useState('');
  const [completed, setCompleted] = useState(false);
  const [togglingComplete, setTogglingComplete] = useState(false);
  const [seekSeconds, setSeekSeconds] = useState(0);

  const activeCourse = course || HOME_COURSES[8];
  const [aiExplanation, setAiExplanation] = useState(activeCourse.aiReason || '');
  const [aiGeneratedFlag, setAiGeneratedFlag] = useState(activeCourse.aiGenerated ?? true);
  const [loadingExplanation, setLoadingExplanation] = useState(false);
  const [aiError, setAiError] = useState('');

  useEffect(() => {
    setSeekSeconds(0);
    setNoteStatus('');
    setNoteError('');
    setAiError('');
    setAiExplanation(activeCourse.aiReason || '');
    setAiGeneratedFlag(activeCourse.aiGenerated ?? true);

    if (!activeCourse?.videoId || !isAuthenticated) {
      setNotes('');
      setCompleted(false);
      return;
    }

    let cancelled = false;
    setLoadingNotes(true);

    historyApi
      .recordWatch({
        videoId: activeCourse.videoId,
        title: activeCourse.title,
        thumbnailUrl: activeCourse.thumbnailUrl,
        channelTitle: activeCourse.channelTitle,
      })
      .then((entry) => {
        if (!cancelled && entry) {
          setCompleted(Boolean(entry.completed));
        }
      })
      .catch(() => {});

    profileApi
      .getNote(activeCourse.videoId)
      .then((content) => {
        if (!cancelled) setNotes(content || '');
      })
      .catch(() => {
        if (!cancelled) setNoteError('Could not load saved notes.');
      })
      .finally(() => {
        if (!cancelled) setLoadingNotes(false);
      });

    if (!activeCourse.aiReason) {
      setLoadingExplanation(true);
      aiApi
        .explainCourse({
          videoId: activeCourse.videoId,
          title: activeCourse.title,
          channelTitle: activeCourse.channelTitle,
          level: activeCourse.level,
        })
        .then((res) => {
          if (!cancelled && res?.explanation) {
            setAiExplanation(res.explanation);
            setAiGeneratedFlag(Boolean(res.aiGenerated));
          }
        })
        .catch((err) => {
          if (!cancelled) {
            setAiError(
              err.response?.data?.message || 'AI explanation is currently unavailable.'
            );
          }
        })
        .finally(() => {
          if (!cancelled) setLoadingExplanation(false);
        });
    }

    return () => {
      cancelled = true;
    };
  }, [
    activeCourse?.videoId,
    activeCourse?.title,
    activeCourse?.thumbnailUrl,
    activeCourse?.channelTitle,
    activeCourse?.level,
    activeCourse?.aiReason,
    activeCourse?.aiGenerated,
    isAuthenticated,
  ]);

  const handleToggleComplete = async () => {
    if (!isAuthenticated) {
      onAuthClick?.('login');
      return;
    }
    if (!activeCourse?.videoId || togglingComplete) return;
    const next = !completed;
    setTogglingComplete(true);
    try {
      const updated = await historyApi.setCompleted(activeCourse.videoId, next);
      setCompleted(Boolean(updated?.completed));
    } catch (err) {
      setNoteError(err.response?.data?.message || 'Could not update completion status.');
    } finally {
      setTogglingComplete(false);
    }
  };

  const persistNotes = async (nextContent) => {
    if (!isAuthenticated) {
      onAuthClick?.('login');
      return;
    }
    if (!activeCourse?.videoId) return;

    setSavingNote(true);
    setNoteError('');
    try {
      await profileApi.saveNote(activeCourse.videoId, nextContent);
      setNotes(nextContent);
      setNoteStatus('Saved');
      setTimeout(() => setNoteStatus(''), 2500);
    } catch (err) {
      setNoteError(err.response?.data?.message || 'Could not save study notes.');
    } finally {
      setSavingNote(false);
    }
  };

  const handleDeleteNote = async () => {
    if (!isAuthenticated || !activeCourse?.videoId) return;
    setSavingNote(true);
    setNoteError('');
    try {
      await profileApi.deleteNote(activeCourse.videoId);
      setNotes('');
      setNoteStatus('Deleted');
      setTimeout(() => setNoteStatus(''), 2500);
    } catch (err) {
      setNoteError(err.response?.data?.message || 'Could not delete note.');
    } finally {
      setSavingNote(false);
    }
  };

  const handleQuickNoteSubmit = async (e) => {
    e.preventDefault();
    const trimmed = quickNote.trim();
    if (!trimmed) return;
    const combined = notes ? `${notes}\n${trimmed}` : trimmed;
    await persistNotes(combined);
    setQuickNote('');
  };

  const relatedCourses = HOME_COURSES.filter(
    (c) => c.videoId !== activeCourse.videoId
  ).slice(0, 2);

  const parsedNoteLines = notes
    .split('\n')
    .map((line) => line.trim())
    .filter(Boolean);

  const headerLeft = (
    <div className="flex items-center gap-gutter-md min-w-0">
      <button
        type="button"
        onClick={onBack}
        aria-label="Back"
        className="inline-flex items-center justify-center w-8 h-8 rounded text-on-surface-variant hover:bg-surface-container hover:text-on-surface transition-colors duration-state-change shrink-0"
      >
        <span className="material-symbols-outlined text-title-md" aria-hidden="true">arrow_back</span>
      </button>
      <span className="font-mono text-mono-sm text-on-surface-variant hidden sm:inline shrink-0">
        {activeCourse.category ? `${activeCourse.category.toUpperCase()} /` : 'Course /'}
      </span>
      <h1 className="font-title text-title-md text-on-surface truncate">{activeCourse.title}</h1>
    </div>
  );

  const headerRight = (
    <div className="flex items-center gap-gutter-sm shrink-0">
      {activeCourse.durationSeconds ? (
        <span className="font-mono text-mono-sm text-on-surface-variant tabular-nums hidden sm:inline">
          {formatDuration(activeCourse.durationSeconds)}
        </span>
      ) : null}
      <button
        type="button"
        onClick={() => onSave?.(activeCourse)}
        className="inline-flex items-center justify-center gap-gutter-xs px-gutter-md py-gutter-xs rounded bg-surface-container border border-outline-variant text-on-surface font-label text-label-md hover:bg-surface-container-high transition-colors duration-state-change"
      >
        <span className="material-symbols-outlined text-title-md" aria-hidden="true">playlist_add</span>
        <span>Save to Playlist</span>
      </button>
    </div>
  );

  const embedUrl = `https://www.youtube-nocookie.com/embed/${activeCourse.videoId}?autoplay=1&rel=0${
    seekSeconds > 0 ? `&start=${seekSeconds}` : ''
  }`;

  return (
    <AppShell
      activeView="watch"
      pageTitle={activeCourse.title}
      onNavigate={onNavigate}
      onAuthClick={onAuthClick}
      headerLeft={headerLeft}
      headerRight={headerRight}
    >
      <main className="flex-1 max-w-[1440px] w-full mx-auto grid grid-cols-1 xl:grid-cols-12 items-start">
        {/* Left Column: Dominant Video Player + Editorial Info */}
        <div className="xl:col-span-8 p-gutter-lg lg:p-gutter-xl flex flex-col gap-gutter-lg">
          <section aria-label="Video player" className="flex flex-col gap-gutter-md">
            <div className="relative aspect-video rounded-md overflow-hidden bg-surface-container border border-outline-variant">
              <iframe
                key={`${activeCourse.videoId}-${seekSeconds}`}
                title={activeCourse.title}
                src={embedUrl}
                allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
                allowFullScreen
                className="w-full h-full border-0"
              />
            </div>

            {/* Title & Creator Row */}
            <div className="flex flex-col sm:flex-row sm:items-start justify-between gap-gutter-md pt-gutter-xs">
              <div className="flex flex-col gap-gutter-xs">
                <h2 className="font-headline text-headline-md text-on-surface">
                  {activeCourse.title}
                </h2>
                <p className="font-body text-body-md text-on-surface-variant">
                  {activeCourse.channelTitle}
                  {activeCourse.views ? (
                    <>
                      {' '}
                      • <span className="font-mono text-mono-sm tabular-nums">{formatViews(activeCourse.views)}</span>
                    </>
                  ) : null}
                  {activeCourse.level ? ` • ${activeCourse.level}` : ''}
                </p>
              </div>

              <button
                type="button"
                disabled={togglingComplete}
                onClick={handleToggleComplete}
                className={`inline-flex items-center gap-gutter-xs px-gutter-md py-gutter-xs rounded border font-label text-label-md transition-colors duration-state-change shrink-0 ${
                  completed
                    ? 'bg-success-container border-success/40 text-on-success-container'
                    : 'bg-surface-container border-outline-variant text-on-surface hover:border-success/60 hover:text-success'
                }`}
              >
                <span
                  className={`material-symbols-outlined text-body-lg text-success ${
                    completed ? 'material-symbols-filled' : ''
                  }`}
                  aria-hidden="true"
                >
                  check_circle
                </span>
                <span>{completed ? 'Completed' : 'Mark Complete'}</span>
              </button>
            </div>

            {aiExplanation && (
              <p className="font-body text-body-md text-on-surface-variant max-w-prose text-pretty">
                {aiExplanation}
              </p>
            )}
          </section>

          {/* Up Next / Related Courses */}
          <section
            aria-labelledby="related-heading"
            className="pt-gutter-lg border-t border-outline-variant flex flex-col gap-gutter-md"
          >
            <h2 id="related-heading" className="font-title text-title-md text-on-surface">
              Up next in catalog
            </h2>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-gutter-lg">
              {relatedCourses.map((rel) => (
                <button
                  key={rel.id}
                  type="button"
                  onClick={() => onWatchCourse?.(rel)}
                  className="group flex items-center gap-gutter-md text-left"
                >
                  <img
                    src={rel.thumbnailUrl}
                    alt={rel.title}
                    className="w-32 aspect-video rounded-sm object-cover shrink-0 border border-outline-variant"
                  />
                  <div className="min-w-0">
                    <p className="font-title text-title-sm text-on-surface group-hover:text-primary transition-colors duration-state-change line-clamp-2">
                      {rel.title}
                    </p>
                    <p className="font-mono text-mono-sm text-on-surface-variant tabular-nums pt-gutter-xs">
                      {rel.durationSeconds ? `${formatDuration(rel.durationSeconds)} • ` : ''}
                      {rel.channelTitle}
                    </p>
                  </div>
                </button>
              ))}
            </div>
          </section>
        </div>

        {/* Right Column: Integrated AI & Notes Pane */}
        <aside
          aria-label="AI Explanation and Study Notes"
          className="xl:col-span-4 xl:min-h-[calc(100vh-3.5rem)] border-t xl:border-t-0 xl:border-l border-outline-variant bg-surface-container-low p-gutter-lg flex flex-col gap-gutter-lg"
        >
          {/* Underline Tabs */}
          <div role="tablist" className="flex items-center justify-between border-b border-outline-variant pb-gutter-sm">
            <div className="flex items-center gap-gutter-lg">
              <button
                role="tab"
                aria-selected={activeTab === 'ai'}
                type="button"
                onClick={() => setActiveTab('ai')}
                className={`font-label text-label-md pb-gutter-sm -mb-[9px] transition-colors duration-state-change ${
                  activeTab === 'ai'
                    ? 'text-on-surface border-b-2 border-primary'
                    : 'text-on-surface-variant hover:text-on-surface'
                }`}
              >
                AI Explanation
              </button>
              <button
                role="tab"
                aria-selected={activeTab === 'notes'}
                type="button"
                onClick={() => setActiveTab('notes')}
                className={`font-label text-label-md pb-gutter-sm -mb-[9px] transition-colors duration-state-change ${
                  activeTab === 'notes'
                    ? 'text-on-surface border-b-2 border-primary'
                    : 'text-on-surface-variant hover:text-on-surface'
                }`}
              >
                Notes ({parsedNoteLines.length})
              </button>
            </div>

            {noteStatus && (
              <span className="font-mono text-mono-sm text-success">{noteStatus}</span>
            )}
          </div>

          {noteError && (
            <div className="rounded bg-error/10 border border-error/30 px-gutter-md py-gutter-sm text-error font-body text-body-sm">
              {noteError}
            </div>
          )}

          {activeTab === 'ai' ? (
            <div role="tabpanel" className="flex flex-col gap-gutter-lg">
              <div className="flex flex-col gap-gutter-sm">
                <span className="font-mono text-mono-sm text-secondary">
                  {aiGeneratedFlag === false ? 'Heuristic Note' : 'AI Study Verdict'} • {activeCourse.level || 'Curated'}
                </span>
                <h3 className="font-title text-title-md text-on-surface">
                  Why this course stands out
                </h3>
                {loadingExplanation ? (
                  <p className="font-body text-body-sm text-on-surface-variant">
                    Generating AI explanation with Groq Llama 3.1...
                  </p>
                ) : aiExplanation ? (
                  <p className="font-body text-body-md text-on-surface-variant text-pretty">
                    {aiExplanation}
                  </p>
                ) : aiError ? (
                  <p className="font-body text-body-sm text-error">{aiError}</p>
                ) : (
                  <p className="font-body text-body-sm text-on-surface-variant">
                    Sign in to generate an on-demand Groq AI explanation for this course.
                  </p>
                )}
              </div>

              <div className="flex flex-col gap-gutter-sm pt-gutter-md border-t border-outline-variant">
                <p className="font-label text-label-sm text-on-surface-variant">Study companion</p>
                <button
                  type="button"
                  onClick={() => onOpenAssistant?.(activeCourse)}
                  className="w-full flex items-center justify-between px-gutter-md py-gutter-sm rounded bg-surface-container border border-outline-variant text-on-surface hover:border-primary/60 transition-colors duration-state-change"
                >
                  <span className="flex items-center gap-gutter-xs font-label text-label-md">
                    <span className="material-symbols-outlined text-title-md text-primary" aria-hidden="true">
                      auto_awesome
                    </span>
                    <span>Ask AI About This Course</span>
                  </span>
                  <span className="font-label text-label-sm text-on-surface-variant">Open →</span>
                </button>
              </div>

              {/* Quiet Inline Note Composer */}
              <form
                onSubmit={handleQuickNoteSubmit}
                className="pt-gutter-md border-t border-outline-variant flex flex-col gap-gutter-sm"
              >
                <label htmlFor="quick-note" className="font-label text-label-sm text-on-surface">
                  Add timestamped note
                </label>
                <textarea
                  id="quick-note"
                  rows={3}
                  value={quickNote}
                  onChange={(e) => setQuickNote(e.target.value)}
                  placeholder="e.g. 14:22 - Chain rule accumulates gradients with +="
                  className="w-full rounded bg-surface-container border border-outline-variant p-gutter-sm text-body-sm text-on-surface placeholder:text-on-surface-variant focus:border-primary focus:outline-none focus:ring-0"
                />
                <button
                  type="submit"
                  disabled={savingNote}
                  className="w-full py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight disabled:opacity-50 transition-colors duration-state-change"
                >
                  {savingNote ? 'Saving...' : isAuthenticated ? 'Save Note' : 'Sign In to Save Notes'}
                </button>
              </form>
            </div>
          ) : (
            <div role="tabpanel" className="flex flex-col gap-gutter-md">
              <div className="flex flex-col gap-gutter-xs">
                <label htmlFor="full-notes-editor" className="font-label text-label-sm text-on-surface-variant">
                  Study notes &amp; timestamps
                </label>
                <textarea
                  id="full-notes-editor"
                  rows={9}
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  disabled={!isAuthenticated || loadingNotes}
                  placeholder={
                    loadingNotes
                      ? 'Loading saved notes...'
                      : isAuthenticated
                      ? 'Write key timestamps, formulas, or exam takeaways...\n12:40 - Core concept breakdown'
                      : 'Sign in to save study notes across sessions.'
                  }
                  className="w-full rounded bg-surface-container border border-outline-variant p-gutter-sm text-body-sm text-on-surface placeholder:text-on-surface-variant focus:border-primary focus:outline-none focus:ring-0 disabled:opacity-60"
                />
              </div>

              {isAuthenticated ? (
                <div className="flex items-center gap-gutter-sm">
                  <button
                    type="button"
                    disabled={savingNote || loadingNotes}
                    onClick={() => persistNotes(notes)}
                    className="flex-1 py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight disabled:opacity-50 transition-colors duration-state-change"
                  >
                    {savingNote ? 'Saving Notes...' : 'Save Study Notes'}
                  </button>
                  {notes.trim() && (
                    <button
                      type="button"
                      disabled={savingNote || loadingNotes}
                      onClick={handleDeleteNote}
                      className="px-gutter-md py-gutter-sm rounded bg-surface-container border border-outline-variant text-error font-label text-label-md hover:border-error/50 disabled:opacity-50 transition-colors duration-state-change"
                    >
                      Clear
                    </button>
                  )}
                </div>
              ) : (
                <button
                  type="button"
                  onClick={() => onAuthClick?.('login')}
                  className="w-full py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight transition-colors duration-state-change"
                >
                  Sign In to Sync Notes
                </button>
              )}

              {parsedNoteLines.length > 0 && (
                <div className="pt-gutter-md border-t border-outline-variant flex flex-col divide-y divide-outline-variant">
                  {parsedNoteLines.map((line, i) => {
                    const match = line.match(/^(\d{1,2}:\d{2}(?::\d{2})?)\s*[-–:]?\s*(.*)$/);
                    return (
                      <div key={i} className="py-gutter-sm flex flex-col gap-gutter-xs">
                        {match ? (
                          <>
                            <button
                              type="button"
                              onClick={() => setSeekSeconds(parseTimestampToSeconds(match[1]))}
                              className="self-start font-mono text-mono-sm text-secondary hover:text-primary tabular-nums"
                              title={`Jump to ${match[1]}`}
                            >
                              {match[1]} →
                            </button>
                            <p className="font-body text-body-sm text-on-surface">{match[2]}</p>
                          </>
                        ) : (
                          <p className="font-body text-body-sm text-on-surface">{line}</p>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          )}
        </aside>
      </main>
    </AppShell>
  );
}
