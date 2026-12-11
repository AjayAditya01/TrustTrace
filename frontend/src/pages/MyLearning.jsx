import React, { useState, useEffect, useMemo, useCallback } from 'react';
import AppShell from '../components/AppShell';
import { playlistApi } from '../api/playlistApi';
import { historyApi } from '../api/historyApi';
import { useAuth } from '../hooks/useAuth';

const FALLBACK_THUMB =
  'https://images.unsplash.com/photo-1516116211227-bbc13c744ef5?w=640&q=80';

export default function MyLearning({
  initialTab = 'playlists',
  onNavigate,
  onSearch,
  onWatchCourse,
  onAuthClick,
}) {
  const { isAuthenticated } = useAuth();
  const [activeTab, setActiveTab] = useState(initialTab);
  const [playlists, setPlaylists] = useState([]);
  const [selectedPlaylistId, setSelectedPlaylistId] = useState(null);
  const [history, setHistory] = useState([]);
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  const [showCreateForm, setShowCreateForm] = useState(false);
  const [newPlaylistName, setNewPlaylistName] = useState('');
  const [creating, setCreating] = useState(false);

  const [renamingPlaylistId, setRenamingPlaylistId] = useState(null);
  const [renameValue, setRenameValue] = useState('');
  const [savingPlaylist, setSavingPlaylist] = useState(false);

  useEffect(() => {
    setActiveTab(initialTab);
  }, [initialTab]);

  const showToast = (msg) => {
    setSuccessMsg(msg);
    setTimeout(() => setSuccessMsg(''), 3000);
  };

  const loadLibrary = useCallback(async () => {
    setLoading(true);
    setErrorMsg('');
    try {
      const [plData, histData] = await Promise.all([
        playlistApi.getPlaylists(),
        historyApi.getHistory(),
      ]);
      const safePlaylists = Array.isArray(plData) ? plData : [];
      const safeHistory = Array.isArray(histData) ? histData : [];
      setPlaylists(safePlaylists);
      setHistory(safeHistory);
      if (safePlaylists.length > 0) {
        setSelectedPlaylistId((prev) => prev || safePlaylists[0].id);
      }
    } catch (err) {
      setErrorMsg(
        err.response?.data?.message || 'Failed to load learning library.'
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (isAuthenticated) {
      loadLibrary();
    } else {
      setPlaylists([]);
      setHistory([]);
      setErrorMsg('');
    }
  }, [isAuthenticated, loadLibrary]);

  const handleCreatePlaylist = async (e) => {
    e.preventDefault();
    if (!isAuthenticated) {
      onAuthClick?.('login');
      return;
    }
    const trimmed = newPlaylistName.trim();
    if (!trimmed) return;

    setCreating(true);
    setErrorMsg('');
    try {
      const created = await playlistApi.createPlaylist(trimmed);
      setPlaylists((prev) => [created, ...prev]);
      setSelectedPlaylistId(created.id);
      setNewPlaylistName('');
      setShowCreateForm(false);
      showToast(`Created playlist "${created.name}".`);
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Could not create playlist.');
    } finally {
      setCreating(false);
    }
  };

  const handleRenamePlaylist = async (e) => {
    e.preventDefault();
    const trimmed = renameValue.trim();
    if (!trimmed || !renamingPlaylistId) return;

    setSavingPlaylist(true);
    setErrorMsg('');
    try {
      const updated = await playlistApi.updatePlaylist(renamingPlaylistId, trimmed);
      setPlaylists((prev) =>
        prev.map((pl) => (pl.id === renamingPlaylistId ? updated : pl))
      );
      setRenamingPlaylistId(null);
      setRenameValue('');
      showToast('Playlist renamed.');
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Could not rename playlist.');
    } finally {
      setSavingPlaylist(false);
    }
  };

  const handleDeletePlaylist = async (playlist) => {
    if (!window.confirm(`Delete playlist "${playlist.name}"?`)) return;
    setErrorMsg('');
    try {
      await playlistApi.deletePlaylist(playlist.id);
      setPlaylists((prev) => {
        const remaining = prev.filter((pl) => pl.id !== playlist.id);
        if (selectedPlaylistId === playlist.id) {
          setSelectedPlaylistId(remaining[0]?.id || null);
        }
        return remaining;
      });
      showToast(`Deleted "${playlist.name}".`);
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Could not delete playlist.');
    }
  };

  const handleRemoveItem = async (playlistId, itemId) => {
    setErrorMsg('');
    try {
      await playlistApi.removeItem(playlistId, itemId);
      setPlaylists((prev) =>
        prev.map((pl) =>
          pl.id === playlistId
            ? { ...pl, items: (pl.items || []).filter((item) => item.id !== itemId) }
            : pl
        )
      );
      showToast('Course removed from playlist.');
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Failed to remove course.');
    }
  };

  const handleDeleteHistoryItem = async (id) => {
    setErrorMsg('');
    try {
      await historyApi.deleteHistoryItem(id);
      setHistory((prev) => prev.filter((item) => item.id !== id));
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Failed to remove history item.');
    }
  };

  const handleClearHistory = async () => {
    if (!window.confirm('Clear your entire watch history?')) return;
    setErrorMsg('');
    try {
      await historyApi.clearHistory();
      setHistory([]);
      showToast('Watch history cleared.');
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Failed to clear history.');
    }
  };

  const allSavedVideos = useMemo(() => {
    const items = [];
    playlists.forEach((pl) => {
      (pl.items || []).forEach((item) => {
        items.push({ ...item, playlistId: pl.id, playlistName: pl.name });
      });
    });
    return items;
  }, [playlists]);

  const selectedPlaylist =
    playlists.find((p) => p.id === selectedPlaylistId) || playlists[0] || null;

  const shellActiveView =
    activeTab === 'playlists' && initialTab === 'playlists' ? 'playlists' : 'my-learning';

  return (
    <AppShell
      activeView={shellActiveView}
      pageTitle="My Learning"
      searchPlaceholder="Search playlists, saved videos, or history..."
      onNavigate={onNavigate}
      onSearch={onSearch}
      onAuthClick={onAuthClick}
    >
      <main className="flex-1 px-gutter-lg lg:px-gutter-xl py-gutter-xl max-w-[1360px] w-full mx-auto flex flex-col gap-section">
        {/* Library Header & Underline Tabs */}
        <section className="flex flex-col gap-gutter-lg">
          <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-gutter-md">
            <div>
              <h2 className="font-headline text-headline-lg text-on-surface">Learning library</h2>
              <p className="font-body text-body-md text-on-surface-variant pt-gutter-xs">
                Structured YouTube playlists, saved courses, and watch history.
              </p>
            </div>
            <button
              type="button"
              onClick={() => {
                if (!isAuthenticated) {
                  onAuthClick?.('login');
                } else {
                  setShowCreateForm((prev) => !prev);
                }
              }}
              className="inline-flex items-center justify-center gap-gutter-xs px-gutter-md py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight transition-colors duration-state-change shrink-0"
            >
              <span className="material-symbols-outlined text-title-md" aria-hidden="true">add</span>
              <span>New Playlist</span>
            </button>
          </div>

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

          {showCreateForm && isAuthenticated && (
            <form
              onSubmit={handleCreatePlaylist}
              className="flex flex-col sm:flex-row items-stretch sm:items-center gap-gutter-sm rounded-md bg-surface-container border border-outline-variant p-gutter-md"
            >
              <input
                type="text"
                placeholder="e.g. Semester 6 Distributed Systems"
                value={newPlaylistName}
                onChange={(e) => setNewPlaylistName(e.target.value)}
                required
                className="flex-1 rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-sm text-on-surface placeholder:text-on-surface-variant focus:border-primary focus:outline-none focus:ring-0"
              />
              <div className="flex items-center gap-gutter-sm">
                <button
                  type="submit"
                  disabled={creating}
                  className="px-gutter-md py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight disabled:opacity-50"
                >
                  {creating ? 'Creating...' : 'Create Playlist'}
                </button>
                <button
                  type="button"
                  onClick={() => setShowCreateForm(false)}
                  className="px-gutter-md py-gutter-sm rounded bg-surface-container-high text-on-surface-variant font-label text-label-md hover:text-on-surface"
                >
                  Cancel
                </button>
              </div>
            </form>
          )}

          <div className="flex flex-wrap items-center justify-between gap-gutter-md border-b border-outline-variant pb-gutter-sm">
            <div role="tablist" className="flex flex-wrap items-center gap-gutter-lg">
              <button
                role="tab"
                aria-selected={activeTab === 'playlists'}
                type="button"
                onClick={() => setActiveTab('playlists')}
                className={`font-label text-label-md pb-gutter-sm -mb-[9px] transition-colors duration-state-change ${
                  activeTab === 'playlists'
                    ? 'text-on-surface border-b-2 border-primary'
                    : 'text-on-surface-variant hover:text-on-surface'
                }`}
              >
                Playlists ({playlists.length})
              </button>
              <button
                role="tab"
                aria-selected={activeTab === 'saved'}
                type="button"
                onClick={() => setActiveTab('saved')}
                className={`font-label text-label-md pb-gutter-sm -mb-[9px] transition-colors duration-state-change ${
                  activeTab === 'saved'
                    ? 'text-on-surface border-b-2 border-primary'
                    : 'text-on-surface-variant hover:text-on-surface'
                }`}
              >
                Saved Videos ({allSavedVideos.length})
              </button>
              <button
                role="tab"
                aria-selected={activeTab === 'history'}
                type="button"
                onClick={() => setActiveTab('history')}
                className={`font-label text-label-md pb-gutter-sm -mb-[9px] transition-colors duration-state-change ${
                  activeTab === 'history'
                    ? 'text-on-surface border-b-2 border-primary'
                    : 'text-on-surface-variant hover:text-on-surface'
                }`}
              >
                Watch History ({history.length})
              </button>
            </div>

            {activeTab === 'history' && history.length > 0 && (
              <button
                type="button"
                onClick={handleClearHistory}
                className="inline-flex items-center gap-gutter-xs font-label text-label-sm text-error hover:underline"
              >
                <span className="material-symbols-outlined text-body-md" aria-hidden="true">delete</span>
                <span>Clear History</span>
              </button>
            )}
          </div>
        </section>

        {!isAuthenticated ? (
          <section className="rounded-md bg-surface-container border border-outline-variant p-gutter-xl flex flex-col items-start gap-gutter-md">
            <h3 className="font-headline text-headline-sm text-on-surface">
              Sign in to access your learning library
            </h3>
            <p className="font-body text-body-md text-on-surface-variant max-w-prose">
              Your custom playlists, saved YouTube courses, and cross-session watch history are synced to your TrustTrace account.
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
            <p className="font-body text-body-sm text-on-surface-variant">Loading your learning library...</p>
          </div>
        ) : (
          <>
            {activeTab === 'playlists' && (
              <div className="flex flex-col gap-section">
                {playlists.length === 0 ? (
                  <div className="rounded-md bg-surface-container border border-outline-variant p-gutter-xl flex flex-col items-start gap-gutter-sm">
                    <p className="font-headline text-headline-sm text-on-surface">No playlists yet</p>
                    <p className="font-body text-body-md text-on-surface-variant">
                      Create a playlist above or save courses from Discover Courses.
                    </p>
                  </div>
                ) : (
                  <>
                    {/* Borderless Playlists Grid */}
                    <section aria-labelledby="playlists-heading" className="flex flex-col gap-gutter-md">
                      <h2 id="playlists-heading" className="font-headline text-headline-sm text-on-surface">
                        Saved playlists
                      </h2>
                      <div className="grid grid-cols-1 md:grid-cols-3 gap-gutter-xl items-start">
                        {playlists.map((pl) => {
                          const cover = pl.items?.[0]?.thumbnailUrl || FALLBACK_THUMB;
                          const count = pl.items?.length || 0;
                          const isSelected = selectedPlaylist?.id === pl.id;
                          return (
                            <button
                              key={pl.id}
                              type="button"
                              onClick={() => setSelectedPlaylistId(pl.id)}
                              className="group flex flex-col gap-gutter-sm text-left"
                            >
                              <div
                                className={`relative aspect-video rounded-md overflow-hidden bg-surface-container border transition-colors duration-state-change ${
                                  isSelected ? 'border-primary' : 'border-outline-variant'
                                }`}
                              >
                                <img
                                  src={cover}
                                  alt={pl.name}
                                  className="w-full h-full object-cover transition-transform duration-surface-enter group-hover:scale-[1.02]"
                                />
                                <span className="absolute bottom-gutter-sm right-gutter-sm px-gutter-sm py-gutter-xs rounded-sm bg-surface/90 text-on-surface font-mono text-mono-sm tabular-nums">
                                  {count} {count === 1 ? 'video' : 'videos'}
                                </span>
                                <div className="absolute bottom-0 left-0 right-0 h-1 bg-surface-container-highest">
                                  <div
                                    className={`h-full ${isSelected ? 'bg-primary' : 'bg-secondary'}`}
                                    style={{ width: count > 0 ? '65%' : '12%' }}
                                  />
                                </div>
                              </div>
                              <div className="flex items-center justify-between pt-gutter-xs w-full">
                                <h3
                                  className={`font-title text-title-md transition-colors duration-state-change ${
                                    isSelected ? 'text-primary' : 'text-on-surface group-hover:text-primary'
                                  }`}
                                >
                                  {pl.name}
                                </h3>
                                <span className="font-mono text-mono-sm text-on-surface-variant tabular-nums">
                                  {isSelected ? 'Selected' : 'Open'}
                                </span>
                              </div>
                            </button>
                          );
                        })}
                      </div>
                    </section>

                    {/* Selected Playlist Items */}
                    {selectedPlaylist && (
                      <section className="pt-gutter-lg border-t border-outline-variant flex flex-col gap-gutter-md">
                        <div className="flex flex-wrap items-center justify-between gap-gutter-md">
                          {renamingPlaylistId === selectedPlaylist.id ? (
                            <form onSubmit={handleRenamePlaylist} className="flex items-center gap-gutter-sm flex-1 max-w-md">
                              <input
                                type="text"
                                value={renameValue}
                                onChange={(e) => setRenameValue(e.target.value)}
                                required
                                aria-label="Playlist name"
                                className="flex-1 rounded bg-surface-container-low border border-outline-variant px-gutter-sm py-gutter-xs text-body-sm text-on-surface focus:border-primary focus:outline-none"
                              />
                              <button
                                type="submit"
                                disabled={savingPlaylist}
                                className="px-gutter-sm py-gutter-xs rounded bg-primary text-on-primary font-label text-label-sm"
                              >
                                Save
                              </button>
                              <button
                                type="button"
                                onClick={() => setRenamingPlaylistId(null)}
                                className="px-gutter-sm py-gutter-xs rounded bg-surface-container text-on-surface-variant font-label text-label-sm"
                              >
                                Cancel
                              </button>
                            </form>
                          ) : (
                            <h3 className="font-headline text-headline-sm text-on-surface">
                              {selectedPlaylist.name}
                            </h3>
                          )}

                          <div className="flex items-center gap-gutter-md">
                            <span className="font-mono text-mono-sm text-on-surface-variant tabular-nums">
                              {selectedPlaylist.items?.length || 0} courses
                            </span>
                            <button
                              type="button"
                              onClick={() => {
                                setRenamingPlaylistId(selectedPlaylist.id);
                                setRenameValue(selectedPlaylist.name);
                              }}
                              className="font-label text-label-sm text-on-surface-variant hover:text-primary"
                            >
                              Rename
                            </button>
                            <button
                              type="button"
                              onClick={() => handleDeletePlaylist(selectedPlaylist)}
                              className="font-label text-label-sm text-error hover:underline"
                            >
                              Delete Playlist
                            </button>
                          </div>
                        </div>

                        {!selectedPlaylist.items || selectedPlaylist.items.length === 0 ? (
                          <p className="font-body text-body-md text-on-surface-variant">
                            This playlist is currently empty. Add courses from Discover Courses.
                          </p>
                        ) : (
                          <div className="divide-y divide-outline-variant border-t border-b border-outline-variant">
                            {selectedPlaylist.items.map((item) => (
                              <div
                                key={item.id}
                                className="py-gutter-md flex flex-col sm:flex-row sm:items-center justify-between gap-gutter-md group"
                              >
                                <div
                                  onClick={() => onWatchCourse?.(item)}
                                  className="flex items-center gap-gutter-md min-w-0 cursor-pointer"
                                >
                                  <img
                                    src={item.thumbnailUrl || FALLBACK_THUMB}
                                    alt={item.title}
                                    className="w-24 aspect-video rounded-sm object-cover shrink-0 border border-outline-variant"
                                  />
                                  <div className="min-w-0">
                                    <p className="font-title text-title-sm text-on-surface group-hover:text-primary transition-colors duration-state-change truncate">
                                      {item.title}
                                    </p>
                                    <p className="font-body text-body-sm text-on-surface-variant">
                                      {item.channelTitle}
                                    </p>
                                  </div>
                                </div>
                                <div className="flex items-center gap-gutter-md shrink-0">
                                  <button
                                    type="button"
                                    onClick={() => onWatchCourse?.(item)}
                                    className="font-label text-label-sm text-primary hover:text-highlight"
                                  >
                                    Watch →
                                  </button>
                                  <button
                                    type="button"
                                    onClick={() => handleRemoveItem(selectedPlaylist.id, item.id)}
                                    aria-label={`Remove ${item.title}`}
                                    className="inline-flex items-center justify-center w-8 h-8 rounded text-on-surface-variant hover:text-error hover:bg-surface-container transition-colors duration-state-change"
                                  >
                                    <span className="material-symbols-outlined text-title-md" aria-hidden="true">
                                      delete
                                    </span>
                                  </button>
                                </div>
                              </div>
                            ))}
                          </div>
                        )}
                      </section>
                    )}
                  </>
                )}
              </div>
            )}

            {activeTab === 'saved' && (
              <section className="flex flex-col gap-gutter-md">
                <h2 className="font-headline text-headline-sm text-on-surface">All saved videos</h2>
                {allSavedVideos.length === 0 ? (
                  <p className="font-body text-body-md text-on-surface-variant">
                    No saved videos yet.
                  </p>
                ) : (
                  <div className="divide-y divide-outline-variant border-t border-b border-outline-variant">
                    {allSavedVideos.map((item) => (
                      <div
                        key={`${item.playlistId}-${item.id}`}
                        className="py-gutter-md flex flex-col sm:flex-row sm:items-center justify-between gap-gutter-md group"
                      >
                        <div
                          onClick={() => onWatchCourse?.(item)}
                          className="flex items-center gap-gutter-md min-w-0 cursor-pointer"
                        >
                          <img
                            src={item.thumbnailUrl || FALLBACK_THUMB}
                            alt={item.title}
                            className="w-24 aspect-video rounded-sm object-cover shrink-0 border border-outline-variant"
                          />
                          <div className="min-w-0">
                            <p className="font-title text-title-sm text-on-surface group-hover:text-primary transition-colors duration-state-change truncate">
                              {item.title}
                            </p>
                            <p className="font-body text-body-sm text-on-surface-variant">
                              {item.channelTitle} • {item.playlistName}
                            </p>
                          </div>
                        </div>
                        <div className="flex items-center gap-gutter-md shrink-0">
                          <button
                            type="button"
                            onClick={() => onWatchCourse?.(item)}
                            className="font-label text-label-sm text-primary hover:text-highlight"
                          >
                            Watch →
                          </button>
                          <button
                            type="button"
                            onClick={() => handleRemoveItem(item.playlistId, item.id)}
                            aria-label={`Remove ${item.title}`}
                            className="inline-flex items-center justify-center w-8 h-8 rounded text-on-surface-variant hover:text-error hover:bg-surface-container"
                          >
                            <span className="material-symbols-outlined text-title-md" aria-hidden="true">
                              delete
                            </span>
                          </button>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </section>
            )}

            {activeTab === 'history' && (
              <section aria-labelledby="history-heading" className="flex flex-col gap-gutter-md">
                <h2 id="history-heading" className="font-headline text-headline-sm text-on-surface">
                  Recent watch history
                </h2>
                {history.length === 0 ? (
                  <p className="font-body text-body-md text-on-surface-variant">
                    Your watch history is clear. Courses you watch will appear here automatically.
                  </p>
                ) : (
                  <div className="divide-y divide-outline-variant border-t border-b border-outline-variant">
                    {history.map((item) => (
                      <div
                        key={item.id}
                        className="py-gutter-md flex flex-col sm:flex-row sm:items-center justify-between gap-gutter-md group"
                      >
                        <button
                          type="button"
                          onClick={() => onWatchCourse?.(item)}
                          className="flex items-center gap-gutter-md min-w-0 text-left flex-1"
                        >
                          <img
                            src={item.thumbnailUrl || FALLBACK_THUMB}
                            alt={item.title}
                            className="w-24 aspect-video rounded-sm object-cover shrink-0 border border-outline-variant"
                          />
                          <div className="min-w-0">
                            <p className="font-title text-title-sm text-on-surface group-hover:text-primary transition-colors duration-state-change truncate">
                              {item.title}
                            </p>
                            <p className="font-body text-body-sm text-on-surface-variant">
                              {item.channelTitle}
                              {item.watchedAt
                                ? ` • ${new Date(item.watchedAt).toLocaleDateString()} at ${new Date(
                                    item.watchedAt
                                  ).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}`
                                : ''}
                              {item.completed ? ' • Completed' : ''}
                            </p>
                          </div>
                        </button>
                        <div className="flex items-center gap-gutter-md shrink-0">
                          <button
                            type="button"
                            onClick={() => onWatchCourse?.(item)}
                            className="font-label text-label-sm text-primary hover:text-highlight"
                          >
                            Resume →
                          </button>
                          <button
                            type="button"
                            onClick={() => handleDeleteHistoryItem(item.id)}
                            aria-label={`Remove ${item.title} from history`}
                            className="inline-flex items-center justify-center w-8 h-8 rounded text-on-surface-variant hover:text-error hover:bg-surface-container"
                          >
                            <span className="material-symbols-outlined text-title-md" aria-hidden="true">
                              delete
                            </span>
                          </button>
                        </div>
                      </div>
                    ))}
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
