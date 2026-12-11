import React, { useState, useEffect, useRef, useMemo } from 'react';
import AppShell from '../components/AppShell';
import { HOME_COURSES } from '../utils/dummyData';
import { formatDuration } from '../utils/formatters';
import { profileApi } from '../api/profileApi';
import { aiApi } from '../api/aiApi';
import { useAuth } from '../hooks/useAuth';

const PROMPT_CHIPS = [
  'Summarize key takeaways',
  'Quiz me on core concepts',
  'Explain common interview pitfalls',
];

export default function AiAssistant({
  activeCourse,
  onNavigate,
  onSearch,
  onWatchCourse,
  onAuthClick,
}) {
  const { isAuthenticated } = useAuth();
  const [selectedCourse, setSelectedCourse] = useState(activeCourse || HOME_COURSES[8]);
  const [savedNotes, setSavedNotes] = useState('');
  const [input, setInput] = useState('');
  const [messages, setMessages] = useState([]);
  const [sending, setSending] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const msgCounterRef = useRef(0);

  const nextId = (prefix) => {
    msgCounterRef.current += 1;
    return `${prefix}-${msgCounterRef.current}`;
  };

  useEffect(() => {
    if (activeCourse) {
      setSelectedCourse(activeCourse);
    }
  }, [activeCourse]);

  const contextCourses = useMemo(() => {
    const map = new Map();
    if (selectedCourse?.videoId) {
      map.set(selectedCourse.videoId, selectedCourse);
    }
    HOME_COURSES.forEach((c) => {
      if (!map.has(c.videoId)) {
        map.set(c.videoId, c);
      }
    });
    return Array.from(map.values());
  }, [selectedCourse]);

  useEffect(() => {
    setErrorMsg('');
    setMessages([
      {
        id: 'welcome',
        role: 'assistant',
        ref: selectedCourse.level || 'Context Ready',
        body: `Studying "${selectedCourse.title}" by ${selectedCourse.channelTitle}. ${
          selectedCourse.aiReason ||
          'Ask about any concept, timestamped formula, or request practice questions.'
        }`,
        code: `Active track: ${selectedCourse.title}`,
        followUps: PROMPT_CHIPS,
      },
    ]);

    if (isAuthenticated && selectedCourse?.videoId) {
      profileApi
        .getNote(selectedCourse.videoId)
        .then((content) => setSavedNotes(content || ''))
        .catch(() => setSavedNotes(''));
    } else {
      setSavedNotes('');
    }
  }, [
    selectedCourse?.videoId,
    selectedCourse?.title,
    selectedCourse?.channelTitle,
    selectedCourse?.level,
    selectedCourse?.aiReason,
    isAuthenticated,
  ]);

  const sendQuestion = async (text) => {
    const trimmed = text.trim();
    if (!trimmed || sending) return;

    if (!isAuthenticated) {
      onAuthClick?.('login');
      return;
    }

    setErrorMsg('');
    const userMsg = {
      id: nextId('u'),
      role: 'user',
      body: trimmed,
    };

    setMessages((prev) => [...prev, userMsg]);
    setInput('');
    setSending(true);

    try {
      const reply = await aiApi.askStudyAssistant({
        videoId: selectedCourse.videoId,
        courseTitle: selectedCourse.title,
        channelTitle: selectedCourse.channelTitle,
        level: selectedCourse.level,
        question: trimmed,
      });

      const aiMsg = {
        id: nextId('a'),
        role: 'assistant',
        ref: reply.ref || 'Groq Llama 3.1',
        body: reply.body,
        code: reply.code,
        followUps: Array.isArray(reply.followUps) ? reply.followUps : [],
      };
      setMessages((prev) => [...prev, aiMsg]);
    } catch (err) {
      const msg =
        err.response?.data?.message ||
        'Could not reach AI Study Assistant. Please try again.';
      setErrorMsg(msg);
    } finally {
      setSending(false);
    }
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    sendQuestion(input);
  };

  const handleResetSession = () => {
    setErrorMsg('');
    setMessages([
      {
        id: nextId('reset'),
        role: 'assistant',
        ref: 'New Session',
        body: `Started a fresh study session for "${selectedCourse.title}". What concept or timestamp would you like to unpack?`,
        followUps: PROMPT_CHIPS,
      },
    ]);
  };

  const noteItems = savedNotes
    .split('\n')
    .map((n) => n.trim())
    .filter(Boolean)
    .slice(0, 4);

  const headerRight = (
    <div className="flex items-center gap-gutter-sm shrink-0">
      <button
        type="button"
        onClick={handleResetSession}
        className="inline-flex items-center justify-center gap-gutter-xs px-gutter-md py-gutter-xs rounded bg-surface-container border border-outline-variant text-on-surface font-label text-label-md hover:bg-surface-container-high transition-colors duration-state-change"
      >
        <span className="material-symbols-outlined text-title-md" aria-hidden="true">add</span>
        <span>New Session</span>
      </button>
    </div>
  );

  return (
    <AppShell
      activeView="ai-assistant"
      pageTitle="AI Study Assistant"
      searchPlaceholder="Search courses, playlists, or notes..."
      onNavigate={onNavigate}
      onSearch={onSearch}
      onAuthClick={onAuthClick}
      headerRight={headerRight}
    >
      <main className="flex-1 max-w-[1440px] w-full mx-auto grid grid-cols-1 xl:grid-cols-12 items-stretch">
        {/* Context Rail */}
        <aside
          aria-label="Course study context"
          className="xl:col-span-4 border-b xl:border-b-0 xl:border-r border-outline-variant bg-surface-container-low p-gutter-lg flex flex-col gap-gutter-xl"
        >
          <div className="flex flex-col gap-gutter-md">
            <div className="flex items-center justify-between">
              <span className="font-label text-label-sm text-on-surface-variant">Active course</span>
              <span className="font-mono text-mono-sm text-secondary">Groq Llama 3.1</span>
            </div>

            <button
              type="button"
              onClick={() => onWatchCourse?.(selectedCourse)}
              className="group flex items-center gap-gutter-md text-left"
            >
              <img
                src={selectedCourse.thumbnailUrl}
                alt={selectedCourse.title}
                className="w-24 aspect-video rounded-sm object-cover shrink-0 border border-outline-variant"
              />
              <div className="min-w-0">
                <h2 className="font-title text-title-sm text-on-surface group-hover:text-primary transition-colors duration-state-change line-clamp-2">
                  {selectedCourse.title}
                </h2>
                <p className="font-mono text-mono-sm text-on-surface-variant tabular-nums pt-gutter-xs">
                  {selectedCourse.durationSeconds
                    ? `${formatDuration(selectedCourse.durationSeconds)} • `
                    : ''}
                  {selectedCourse.channelTitle}
                </p>
              </div>
            </button>

            <div className="flex flex-col gap-gutter-xs pt-gutter-xs">
              <label htmlFor="course-context-select" className="font-label text-label-sm text-on-surface-variant">
                Switch study context
              </label>
              <select
                id="course-context-select"
                value={selectedCourse.videoId}
                onChange={(e) => {
                  const found = contextCourses.find((c) => c.videoId === e.target.value);
                  if (found) setSelectedCourse(found);
                }}
                className="w-full rounded bg-surface-container border border-outline-variant px-gutter-sm py-gutter-xs font-body text-body-sm text-on-surface focus:border-primary focus:outline-none"
              >
                {contextCourses.map((c) => (
                  <option key={c.videoId} value={c.videoId}>
                    {c.title}
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div className="flex flex-col gap-gutter-md pt-gutter-lg border-t border-outline-variant">
            <h3 className="font-title text-title-sm text-on-surface">
              {noteItems.length > 0 ? 'Your saved notes' : 'Key takeaways'}
            </h3>
            {noteItems.length > 0 ? (
              <ul className="flex flex-col divide-y divide-outline-variant">
                {noteItems.map((note, idx) => (
                  <li key={idx} className="py-gutter-sm font-body text-body-sm text-on-surface-variant">
                    {note}
                  </li>
                ))}
              </ul>
            ) : (
              <ul className="flex flex-col divide-y divide-outline-variant">
                <li className="py-gutter-sm flex flex-col gap-gutter-xs">
                  <span className="font-label text-label-md text-on-surface">Course focus</span>
                  <p className="font-body text-body-sm text-on-surface-variant text-balance">
                    {selectedCourse.aiReason || 'Core engineering concepts and practical examples.'}
                  </p>
                </li>
                <li className="py-gutter-sm flex flex-col gap-gutter-xs">
                  <span className="font-label text-label-md text-on-surface">Active recall</span>
                  <p className="font-body text-body-sm text-on-surface-variant">
                    Use the prompt chips to quiz yourself or generate a concise summary after watching.
                  </p>
                </li>
              </ul>
            )}
          </div>
        </aside>

        {/* Open Conversation Canvas */}
        <section
          aria-label="AI study conversation"
          className="xl:col-span-8 p-gutter-lg lg:p-gutter-xl flex flex-col justify-between gap-gutter-xl min-h-[640px]"
        >
          <div className="max-w-prose w-full mx-auto flex flex-col gap-gutter-xl">
            {messages.map((msg) =>
              msg.role === 'user' ? (
                <div key={msg.id} className="flex flex-col gap-gutter-xs items-end">
                  <div className="bg-surface-container border border-outline-variant text-on-surface rounded-md px-gutter-md py-gutter-sm max-w-[85%]">
                    <p className="font-body text-body-md">{msg.body}</p>
                  </div>
                </div>
              ) : (
                <div key={msg.id} className="flex flex-col gap-gutter-md">
                  <div className="flex items-center justify-between border-b border-outline-variant pb-gutter-xs">
                    <span className="font-title text-title-sm text-on-surface">Study Companion</span>
                    <span className="font-mono text-mono-sm text-secondary tabular-nums">
                      {msg.ref}
                    </span>
                  </div>
                  <p className="font-body text-body-md text-on-surface-variant text-pretty">
                    {msg.body}
                  </p>
                  {msg.code && (
                    <div className="bg-surface-container-low border border-outline-variant rounded px-gutter-md py-gutter-sm font-mono text-mono-sm text-on-surface">
                      {msg.code}
                    </div>
                  )}
                  {msg.followUps && msg.followUps.length > 0 && (
                    <div className="flex flex-wrap items-center gap-gutter-sm pt-gutter-xs">
                      {msg.followUps.map((chip) => (
                        <button
                          key={chip}
                          type="button"
                          disabled={sending}
                          onClick={() => sendQuestion(chip)}
                          className="px-gutter-md py-gutter-xs rounded-full bg-surface-container border border-outline-variant text-on-surface-variant font-label text-label-sm hover:text-on-surface hover:border-outline disabled:opacity-50 transition-colors duration-state-change"
                        >
                          {chip}
                        </button>
                      ))}
                    </div>
                  )}
                </div>
              )
            )}

            {sending && (
              <div className="flex items-center gap-gutter-sm text-on-surface-variant font-mono text-mono-sm">
                <div className="w-4 h-4 rounded-full border-2 border-outline-variant border-t-primary animate-spin" />
                <span>Generating response with Groq Llama 3.1...</span>
              </div>
            )}

            {errorMsg && (
              <div className="rounded bg-error/10 border border-error/30 px-gutter-md py-gutter-sm text-error font-body text-body-sm">
                {errorMsg}
              </div>
            )}
          </div>

          {/* Prompt Composer */}
          <form
            onSubmit={handleSubmit}
            className="max-w-prose w-full mx-auto pt-gutter-md border-t border-outline-variant"
          >
            {!isAuthenticated && (
              <p className="font-body text-body-sm text-on-surface-variant pb-gutter-sm">
                Sign in to ask Groq AI questions tailored to this course and your saved notes.
              </p>
            )}
            <div className="flex items-center gap-gutter-sm bg-surface-container border border-outline-variant rounded-md px-gutter-md py-gutter-sm focus-within:border-primary transition-colors duration-state-change">
              <input
                type="text"
                aria-label="Ask a question about this course"
                placeholder="Ask about a timestamp, concept, or request practice questions..."
                value={input}
                onChange={(e) => setInput(e.target.value)}
                disabled={sending}
                className="w-full bg-transparent border-none p-0 text-body-md text-on-surface placeholder:text-on-surface-variant focus:outline-none focus:ring-0"
              />
              <button
                type="submit"
                disabled={sending}
                className="px-gutter-md py-gutter-xs rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight disabled:opacity-50 transition-colors duration-state-change shrink-0"
              >
                {sending ? 'Sending...' : isAuthenticated ? 'Send' : 'Sign In'}
              </button>
            </div>
          </form>
        </section>
      </main>
    </AppShell>
  );
}
