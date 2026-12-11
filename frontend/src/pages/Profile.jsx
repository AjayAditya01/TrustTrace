import React, { useState, useEffect, useCallback } from 'react';
import AppShell from '../components/AppShell';
import { profileApi } from '../api/profileApi';
import { useAuth } from '../hooks/useAuth';

const DAY_OPTIONS = ['MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT', 'SUN'];

const GOAL_OPTIONS = [
  'Placements & Interviews',
  'University Exams',
  'Capstone Projects',
  'Full-Stack Mastery',
  'AI & Machine Learning',
  'Cloud & DevOps',
];

export default function Profile({ onNavigate, onSearch, onAuthClick }) {
  const { isAuthenticated, user, updateUser } = useAuth();
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(false);
  const [editing, setEditing] = useState(false);
  const [saving, setSaving] = useState(false);
  const [savedSuccess, setSavedSuccess] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');

  const [name, setName] = useState('');
  const [education, setEducation] = useState('');
  const [college, setCollege] = useState('');

  // Learning preferences state
  const [interests, setInterests] = useState('');
  const [skills, setSkills] = useState('');
  const [skillLevel, setSkillLevel] = useState('Beginner');
  const [learningGoal, setLearningGoal] = useState('Placements & Interviews');
  const [preferredDuration, setPreferredDuration] = useState('any');
  const [dailyStudyMinutes, setDailyStudyMinutes] = useState(60);
  const [preferredStudyDays, setPreferredStudyDays] = useState(['MON', 'TUE', 'WED', 'THU', 'FRI']);
  const [savingPrefs, setSavingPrefs] = useState(false);
  const [prefsSaved, setPrefsSaved] = useState(false);
  const [prefsError, setPrefsError] = useState('');

  const applyPreferences = (prefs) => {
    if (!prefs) return;
    setInterests(prefs.interests || '');
    setSkills(prefs.skills || '');
    setSkillLevel(prefs.skillLevel || 'Beginner');
    setLearningGoal(prefs.learningGoal || 'Placements & Interviews');
    setPreferredDuration(prefs.preferredDuration || 'any');
    setDailyStudyMinutes(prefs.dailyStudyMinutes || 60);
    if (prefs.preferredStudyDays) {
      const days = prefs.preferredStudyDays
        .split(',')
        .map((d) => d.trim().toUpperCase())
        .filter((d) => DAY_OPTIONS.includes(d));
      if (days.length > 0) setPreferredStudyDays(days);
    }
  };

  const loadProfile = useCallback(async () => {
    setLoading(true);
    setErrorMsg('');
    try {
      const data = await profileApi.getProfile();
      setProfile(data);
      setName(data.name || '');
      setEducation(data.education || '');
      setCollege(data.college || '');
      applyPreferences(data.preferences);
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Failed to load profile.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (isAuthenticated) {
      loadProfile();
    } else {
      setProfile(null);
      setErrorMsg('');
    }
  }, [isAuthenticated, loadProfile]);

  const handleSave = async (e) => {
    e.preventDefault();
    setSaving(true);
    setSavedSuccess(false);
    setErrorMsg('');
    try {
      const updated = await profileApi.updateProfile({
        name,
        education,
        college,
      });
      setProfile(updated);
      updateUser?.({
        name: updated.name,
        education: updated.education,
        college: updated.college,
      });
      setEditing(false);
      setSavedSuccess(true);
      setTimeout(() => setSavedSuccess(false), 3000);
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Failed to update profile.');
    } finally {
      setSaving(false);
    }
  };

  const toggleDay = (day) => {
    setPreferredStudyDays((prev) => {
      if (prev.includes(day)) {
        return prev.length > 1 ? prev.filter((d) => d !== day) : prev;
      }
      return DAY_OPTIONS.filter((d) => prev.includes(d) || d === day);
    });
  };

  const handleSavePreferences = async (e) => {
    e.preventDefault();
    setSavingPrefs(true);
    setPrefsSaved(false);
    setPrefsError('');
    try {
      const saved = await profileApi.updatePreferences({
        interests,
        skills,
        skillLevel,
        learningGoal,
        preferredDuration,
        dailyStudyMinutes: Number(dailyStudyMinutes) || 60,
        preferredStudyDays: preferredStudyDays.join(','),
      });
      applyPreferences(saved);
      setPrefsSaved(true);
      setTimeout(() => setPrefsSaved(false), 3000);
    } catch (err) {
      setPrefsError(err.response?.data?.message || 'Failed to save learning preferences.');
    } finally {
      setSavingPrefs(false);
    }
  };

  const displayName = profile?.name || user?.name || 'Learner';
  const displayEmail = profile?.email || user?.email || '';

  return (
    <AppShell
      activeView="profile"
      pageTitle="Profile"
      searchPlaceholder="Search courses, playlists, or notes..."
      onNavigate={onNavigate}
      onSearch={onSearch}
      onAuthClick={onAuthClick}
    >
      <main className="flex-1 px-gutter-lg lg:px-gutter-xl py-gutter-xl max-w-[1360px] w-full mx-auto flex flex-col gap-section">
        <section className="flex flex-col gap-gutter-xs pb-gutter-lg border-b border-outline-variant">
          <h2 className="font-headline text-headline-lg text-on-surface">
            Student Profile &amp; Academic Track
          </h2>
          <p className="font-body text-body-md text-on-surface-variant">
            Manage your academic track, learning goals, and daily study availability for personalized AI recommendations and scheduling.
          </p>
        </section>

        {!isAuthenticated ? (
          <section className="rounded-md bg-surface-container border border-outline-variant p-gutter-xl flex flex-col items-start gap-gutter-md">
            <h3 className="font-headline text-headline-sm text-on-surface">
              Sign in to view your profile
            </h3>
            <p className="font-body text-body-md text-on-surface-variant max-w-prose">
              Keep your degree track, university details, playlists, and learning preferences synced across devices.
            </p>
            <button
              type="button"
              onClick={() => onAuthClick?.('login')}
              className="px-gutter-md py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight transition-colors duration-state-change"
            >
              Sign In
            </button>
          </section>
        ) : loading ? (
          <div className="py-16 flex flex-col items-center justify-center gap-gutter-md">
            <div className="w-8 h-8 rounded-full border-2 border-outline-variant border-t-primary animate-spin" />
            <p className="font-body text-body-sm text-on-surface-variant">Loading profile...</p>
          </div>
        ) : (
          <div className="grid grid-cols-1 xl:grid-cols-12 gap-gutter-xl items-start">
            {/* Summary Column */}
            <section className="xl:col-span-4 rounded-md bg-surface-container border border-outline-variant p-gutter-lg flex flex-col gap-gutter-lg">
              <div className="flex items-center gap-gutter-md">
                <div className="w-14 h-14 rounded-full bg-surface-container-high border border-outline-variant flex items-center justify-center font-headline text-headline-md text-primary shrink-0">
                  {displayName.charAt(0).toUpperCase()}
                </div>
                <div className="min-w-0">
                  <h3 className="font-headline text-headline-sm text-on-surface truncate">
                    {displayName}
                  </h3>
                  <p className="font-body text-body-sm text-on-surface-variant truncate">
                    {displayEmail}
                  </p>
                </div>
              </div>

              <div className="flex flex-col gap-gutter-xs pt-gutter-md border-t border-outline-variant">
                <span className="font-label text-label-sm text-on-surface-variant">Track</span>
                <p className="font-body text-body-md text-on-surface">
                  {profile?.education || 'Not specified'}
                </p>
                <span className="font-label text-label-sm text-on-surface-variant pt-gutter-sm">
                  Institution
                </span>
                <p className="font-body text-body-md text-on-surface">
                  {profile?.college || 'Not specified'}
                </p>
                <span className="font-label text-label-sm text-on-surface-variant pt-gutter-sm">
                  Active Focus
                </span>
                <p className="font-mono text-mono-sm text-secondary">
                  {skillLevel} • {learningGoal} • {dailyStudyMinutes}m/day
                </p>
              </div>

              <div className="grid grid-cols-2 gap-gutter-md pt-gutter-md border-t border-outline-variant">
                <button
                  type="button"
                  onClick={() => onNavigate?.('playlists')}
                  className="rounded bg-surface-container-low border border-outline-variant p-gutter-md text-left hover:border-primary/50 transition-colors duration-state-change"
                >
                  <p className="font-headline text-headline-md text-on-surface tabular-nums">
                    {profile?.playlistCount || 0}
                  </p>
                  <p className="font-label text-label-sm text-on-surface-variant">Playlists</p>
                </button>
                <button
                  type="button"
                  onClick={() => onNavigate?.('history')}
                  className="rounded bg-surface-container-low border border-outline-variant p-gutter-md text-left hover:border-primary/50 transition-colors duration-state-change"
                >
                  <p className="font-headline text-headline-md text-on-surface tabular-nums">
                    {profile?.historyCount || 0}
                  </p>
                  <p className="font-label text-label-sm text-on-surface-variant">Watched</p>
                </button>
              </div>
            </section>

            {/* Edit Forms Column */}
            <div className="xl:col-span-8 flex flex-col gap-gutter-xl">
              <section className="rounded-md bg-surface-container border border-outline-variant p-gutter-lg flex flex-col gap-gutter-lg">
                <div className="flex items-center justify-between border-b border-outline-variant pb-gutter-md">
                  <h3 className="font-headline text-headline-sm text-on-surface">
                    Academic &amp; Personal Details
                  </h3>
                  {!editing && (
                    <button
                      type="button"
                      onClick={() => setEditing(true)}
                      className="px-gutter-md py-gutter-xs rounded bg-surface-container-high border border-outline-variant text-on-surface font-label text-label-md hover:border-primary/50 transition-colors duration-state-change"
                    >
                      Edit Profile
                    </button>
                  )}
                </div>

                {errorMsg && (
                  <div className="rounded bg-error/10 border border-error/30 px-gutter-md py-gutter-sm text-error font-body text-body-sm flex items-center justify-between">
                    <span>{errorMsg}</span>
                    <button type="button" onClick={loadProfile} className="font-label text-label-sm underline">
                      Retry
                    </button>
                  </div>
                )}

                {savedSuccess && (
                  <div className="rounded bg-success-container border border-success/30 px-gutter-md py-gutter-sm text-on-success-container font-body text-body-sm">
                    Profile updated successfully.
                  </div>
                )}

                <form onSubmit={handleSave} className="flex flex-col gap-gutter-md">
                  <div className="grid grid-cols-1 md:grid-cols-2 gap-gutter-md">
                    <div className="flex flex-col gap-gutter-xs">
                      <label className="font-label text-label-sm text-on-surface-variant">
                        Full Name
                      </label>
                      <input
                        type="text"
                        value={name}
                        onChange={(e) => setName(e.target.value)}
                        disabled={!editing}
                        required
                        className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface disabled:opacity-60 focus:border-primary focus:outline-none focus:ring-0"
                      />
                    </div>

                    <div className="flex flex-col gap-gutter-xs">
                      <label className="font-label text-label-sm text-on-surface-variant">
                        Email Address
                      </label>
                      <input
                        type="email"
                        value={displayEmail}
                        disabled
                        className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface-variant opacity-60"
                      />
                    </div>
                  </div>

                  <div className="grid grid-cols-1 md:grid-cols-2 gap-gutter-md">
                    <div className="flex flex-col gap-gutter-xs">
                      <label className="font-label text-label-sm text-on-surface-variant">
                        Education / Degree
                      </label>
                      <input
                        type="text"
                        placeholder="e.g. B.Tech Computer Science"
                        value={education}
                        onChange={(e) => setEducation(e.target.value)}
                        disabled={!editing}
                        className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface placeholder:text-outline disabled:opacity-60 focus:border-primary focus:outline-none focus:ring-0"
                      />
                    </div>

                    <div className="flex flex-col gap-gutter-xs">
                      <label className="font-label text-label-sm text-on-surface-variant">
                        College / University
                      </label>
                      <input
                        type="text"
                        placeholder="e.g. Engineering College"
                        value={college}
                        onChange={(e) => setCollege(e.target.value)}
                        disabled={!editing}
                        className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface placeholder:text-outline disabled:opacity-60 focus:border-primary focus:outline-none focus:ring-0"
                      />
                    </div>
                  </div>

                  {editing && (
                    <div className="flex items-center justify-end gap-gutter-sm pt-gutter-sm">
                      <button
                        type="button"
                        onClick={() => {
                          setEditing(false);
                          setName(profile?.name || '');
                          setEducation(profile?.education || '');
                          setCollege(profile?.college || '');
                        }}
                        disabled={saving}
                        className="px-gutter-md py-gutter-sm rounded bg-surface-container-high border border-outline-variant text-on-surface-variant font-label text-label-md hover:text-on-surface"
                      >
                        Cancel
                      </button>
                      <button
                        type="submit"
                        disabled={saving}
                        className="px-gutter-md py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight disabled:opacity-50"
                      >
                        {saving ? 'Saving...' : 'Save Changes'}
                      </button>
                    </div>
                  )}
                </form>
              </section>

              {/* Learning Interests, Goals & Study Availability */}
              <section className="rounded-md bg-surface-container border border-outline-variant p-gutter-lg flex flex-col gap-gutter-lg">
                <div className="border-b border-outline-variant pb-gutter-md">
                  <h3 className="font-headline text-headline-sm text-on-surface">
                    Learning Interests, Goals &amp; Study Availability
                  </h3>
                  <p className="font-body text-body-sm text-on-surface-variant pt-gutter-xs">
                    TrustTrace AI uses these preferences to rank personalized course suggestions and size your daily study plan.
                  </p>
                </div>

                {prefsError && (
                  <div className="rounded bg-error/10 border border-error/30 px-gutter-md py-gutter-sm text-error font-body text-body-sm">
                    {prefsError}
                  </div>
                )}

                {prefsSaved && (
                  <div className="rounded bg-success-container border border-success/30 px-gutter-md py-gutter-sm text-on-success-container font-body text-body-sm">
                    Learning preferences saved. Personalized recommendations and study planning defaults are updated.
                  </div>
                )}

                <form onSubmit={handleSavePreferences} className="flex flex-col gap-gutter-md">
                  <div className="grid grid-cols-1 md:grid-cols-2 gap-gutter-md">
                    <div className="flex flex-col gap-gutter-xs">
                      <label htmlFor="pref-interests" className="font-label text-label-sm text-on-surface-variant">
                        Learning Interests (comma-separated)
                      </label>
                      <input
                        id="pref-interests"
                        type="text"
                        placeholder="e.g. Python, DSA, React, Distributed Systems"
                        value={interests}
                        onChange={(e) => setInterests(e.target.value)}
                        className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface placeholder:text-outline focus:border-primary focus:outline-none focus:ring-0"
                      />
                    </div>

                    <div className="flex flex-col gap-gutter-xs">
                      <label htmlFor="pref-skills" className="font-label text-label-sm text-on-surface-variant">
                        Current Skills
                      </label>
                      <input
                        id="pref-skills"
                        type="text"
                        placeholder="e.g. Java, SQL, Git"
                        value={skills}
                        onChange={(e) => setSkills(e.target.value)}
                        className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface placeholder:text-outline focus:border-primary focus:outline-none focus:ring-0"
                      />
                    </div>
                  </div>

                  <div className="grid grid-cols-1 md:grid-cols-3 gap-gutter-md">
                    <div className="flex flex-col gap-gutter-xs">
                      <label htmlFor="pref-level" className="font-label text-label-sm text-on-surface-variant">
                        Skill Level
                      </label>
                      <select
                        id="pref-level"
                        value={skillLevel}
                        onChange={(e) => setSkillLevel(e.target.value)}
                        className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface focus:border-primary focus:outline-none"
                      >
                        <option value="Beginner">Beginner</option>
                        <option value="Intermediate">Intermediate</option>
                        <option value="Advanced">Advanced</option>
                      </select>
                    </div>

                    <div className="flex flex-col gap-gutter-xs">
                      <label htmlFor="pref-goal" className="font-label text-label-sm text-on-surface-variant">
                        Primary Learning Goal
                      </label>
                      <select
                        id="pref-goal"
                        value={learningGoal}
                        onChange={(e) => setLearningGoal(e.target.value)}
                        className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface focus:border-primary focus:outline-none"
                      >
                        {GOAL_OPTIONS.map((g) => (
                          <option key={g} value={g}>{g}</option>
                        ))}
                      </select>
                    </div>

                    <div className="flex flex-col gap-gutter-xs">
                      <label htmlFor="pref-duration" className="font-label text-label-sm text-on-surface-variant">
                        Preferred Course Length
                      </label>
                      <select
                        id="pref-duration"
                        value={preferredDuration}
                        onChange={(e) => setPreferredDuration(e.target.value)}
                        className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface focus:border-primary focus:outline-none"
                      >
                        <option value="any">Any Duration</option>
                        <option value="short">Short (&lt; 45 min)</option>
                        <option value="medium">Medium (30m – 3h)</option>
                        <option value="long">Deep Dive (3h+)</option>
                      </select>
                    </div>
                  </div>

                  <div className="grid grid-cols-1 md:grid-cols-2 gap-gutter-md items-start">
                    <div className="flex flex-col gap-gutter-xs">
                      <label htmlFor="pref-daily-mins" className="font-label text-label-sm text-on-surface-variant">
                        Daily Available Study Time (minutes)
                      </label>
                      <input
                        id="pref-daily-mins"
                        type="number"
                        min={15}
                        max={480}
                        step={15}
                        value={dailyStudyMinutes}
                        onChange={(e) => setDailyStudyMinutes(e.target.value)}
                        className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface focus:border-primary focus:outline-none focus:ring-0"
                      />
                    </div>

                    <div className="flex flex-col gap-gutter-xs">
                      <span className="font-label text-label-sm text-on-surface-variant">
                        Preferred Study Days
                      </span>
                      <div className="flex flex-wrap items-center gap-gutter-xs pt-gutter-xs">
                        {DAY_OPTIONS.map((day) => {
                          const active = preferredStudyDays.includes(day);
                          return (
                            <button
                              key={day}
                              type="button"
                              aria-pressed={active}
                              onClick={() => toggleDay(day)}
                              className={`px-gutter-sm py-gutter-xs rounded font-mono text-mono-sm border transition-colors duration-state-change ${
                                active
                                  ? 'bg-primary-container border-primary/50 text-on-primary-container'
                                  : 'bg-surface-container-low border-outline-variant text-on-surface-variant hover:text-on-surface'
                              }`}
                            >
                              {day}
                            </button>
                          );
                        })}
                      </div>
                    </div>
                  </div>

                  <div className="flex items-center justify-end gap-gutter-sm pt-gutter-sm">
                    <button
                      type="submit"
                      disabled={savingPrefs}
                      className="px-gutter-md py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight disabled:opacity-50 transition-colors duration-state-change"
                    >
                      {savingPrefs ? 'Saving Preferences...' : 'Save Learning Preferences'}
                    </button>
                  </div>
                </form>
              </section>
            </div>
          </div>
        )}
      </main>
    </AppShell>
  );
}
