import React, { useState, useEffect } from 'react';
import { useAuth } from '../hooks/useAuth';

export default function AuthModal({ isOpen, onClose, activeTab = 'login', onTabChange, onSuccess }) {
  const { login, register } = useAuth();

  const [tab, setTab] = useState(activeTab);
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [name, setName] = useState('');
  const [education, setEducation] = useState('');
  const [college, setCollege] = useState('');

  const [loading, setLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState('');

  useEffect(() => {
    setTab(activeTab);
    setErrorMessage('');
  }, [activeTab, isOpen]);

  if (!isOpen) return null;

  const handleTabSwitch = (nextTab) => {
    setTab(nextTab);
    setErrorMessage('');
    if (onTabChange) onTabChange(nextTab);
  };

  const handleLoginSubmit = async (e) => {
    e.preventDefault();
    setErrorMessage('');
    setLoading(true);
    try {
      await login({ email, password });
      onClose();
      if (onSuccess) onSuccess();
    } catch (err) {
      const msg =
        err.response?.data?.message ||
        (!err.response && err.message ? err.message : 'Login failed. Please check your credentials.');
      setErrorMessage(msg);
    } finally {
      setLoading(false);
    }
  };

  const handleRegisterSubmit = async (e) => {
    e.preventDefault();
    setErrorMessage('');
    setLoading(true);
    try {
      await register({ name, education, college, email, password });
      onClose();
      if (onSuccess) onSuccess();
    } catch (err) {
      const msg =
        err.response?.data?.message ||
        (!err.response && err.message ? err.message : 'Registration failed. Please try again.');
      setErrorMessage(msg);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-surface/80 backdrop-blur-sm p-gutter-md"
      onClick={onClose}
    >
      <div
        className="w-full max-w-md rounded-lg bg-surface-container border border-outline-variant p-gutter-lg flex flex-col gap-gutter-lg"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between border-b border-outline-variant pb-gutter-sm">
          <div className="flex items-center gap-gutter-lg">
            <button
              type="button"
              onClick={() => handleTabSwitch('login')}
              className={`font-label text-label-lg pb-gutter-sm -mb-[9px] transition-colors duration-state-change ${
                tab === 'login'
                  ? 'text-on-surface border-b-2 border-primary'
                  : 'text-on-surface-variant hover:text-on-surface'
              }`}
            >
              Sign In
            </button>
            <button
              type="button"
              onClick={() => handleTabSwitch('register')}
              className={`font-label text-label-lg pb-gutter-sm -mb-[9px] transition-colors duration-state-change ${
                tab === 'register'
                  ? 'text-on-surface border-b-2 border-primary'
                  : 'text-on-surface-variant hover:text-on-surface'
              }`}
            >
              Create Account
            </button>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close dialog"
            className="inline-flex items-center justify-center w-8 h-8 rounded text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface transition-colors duration-state-change"
          >
            <span className="material-symbols-outlined text-title-md" aria-hidden="true">close</span>
          </button>
        </div>

        {errorMessage && (
          <div className="flex items-center gap-gutter-sm rounded bg-error/10 border border-error/30 px-gutter-md py-gutter-sm text-error font-body text-body-sm">
            <span className="material-symbols-outlined text-title-md shrink-0" aria-hidden="true">error</span>
            <span>{errorMessage}</span>
          </div>
        )}

        {tab === 'login' ? (
          <form className="flex flex-col gap-gutter-md" onSubmit={handleLoginSubmit}>
            <p className="font-body text-body-md text-on-surface-variant">
              Sign in to sync playlists, timestamped study notes, and watch history.
            </p>

            <div className="flex flex-col gap-gutter-xs">
              <label className="font-label text-label-sm text-on-surface-variant">Email Address</label>
              <input
                type="email"
                placeholder="student@college.edu"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
                className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface placeholder:text-outline focus:border-primary focus:outline-none focus:ring-0"
              />
            </div>

            <div className="flex flex-col gap-gutter-xs">
              <label className="font-label text-label-sm text-on-surface-variant">Password</label>
              <input
                type="password"
                placeholder="••••••••"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                required
                className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface placeholder:text-outline focus:border-primary focus:outline-none focus:ring-0"
              />
            </div>

            <button
              type="submit"
              disabled={loading}
              className="mt-gutter-xs w-full py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight disabled:opacity-60 transition-colors duration-state-change"
            >
              {loading ? 'Signing in...' : 'Sign In'}
            </button>
          </form>
        ) : (
          <form className="flex flex-col gap-gutter-md" onSubmit={handleRegisterSubmit}>
            <p className="font-body text-body-md text-on-surface-variant">
              Create your TrustTrace learner profile to organize courses and track progress.
            </p>

            <div className="flex flex-col gap-gutter-xs">
              <label className="font-label text-label-sm text-on-surface-variant">Full Name</label>
              <input
                type="text"
                placeholder="Alex Rivera"
                value={name}
                onChange={(e) => setName(e.target.value)}
                required
                className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface placeholder:text-outline focus:border-primary focus:outline-none focus:ring-0"
              />
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-gutter-md">
              <div className="flex flex-col gap-gutter-xs">
                <label className="font-label text-label-sm text-on-surface-variant">Education / Track</label>
                <input
                  type="text"
                  placeholder="B.Tech CS & AI"
                  value={education}
                  onChange={(e) => setEducation(e.target.value)}
                  className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface placeholder:text-outline focus:border-primary focus:outline-none focus:ring-0"
                />
              </div>
              <div className="flex flex-col gap-gutter-xs">
                <label className="font-label text-label-sm text-on-surface-variant">College / University</label>
                <input
                  type="text"
                  placeholder="University name"
                  value={college}
                  onChange={(e) => setCollege(e.target.value)}
                  className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface placeholder:text-outline focus:border-primary focus:outline-none focus:ring-0"
                />
              </div>
            </div>

            <div className="flex flex-col gap-gutter-xs">
              <label className="font-label text-label-sm text-on-surface-variant">Email Address</label>
              <input
                type="email"
                placeholder="student@college.edu"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
                className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface placeholder:text-outline focus:border-primary focus:outline-none focus:ring-0"
              />
            </div>

            <div className="flex flex-col gap-gutter-xs">
              <label className="font-label text-label-sm text-on-surface-variant">Password</label>
              <input
                type="password"
                placeholder="Min. 6 characters"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                minLength={6}
                required
                className="w-full rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-md text-on-surface placeholder:text-outline focus:border-primary focus:outline-none focus:ring-0"
              />
            </div>

            <button
              type="submit"
              disabled={loading}
              className="mt-gutter-xs w-full py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight disabled:opacity-60 transition-colors duration-state-change"
            >
              {loading ? 'Creating account...' : 'Create Account'}
            </button>
          </form>
        )}
      </div>
    </div>
  );
}
