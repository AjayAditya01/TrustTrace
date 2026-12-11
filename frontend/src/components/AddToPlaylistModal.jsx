import React, { useState, useEffect, useCallback } from 'react';
import { playlistApi } from '../api/playlistApi';

export default function AddToPlaylistModal({ isOpen, onClose, course }) {
  const [playlists, setPlaylists] = useState([]);
  const [loading, setLoading] = useState(true);
  const [newPlaylistName, setNewPlaylistName] = useState('');
  const [creating, setCreating] = useState(false);
  const [savedStatus, setSavedStatus] = useState({});
  const [errorMsg, setErrorMsg] = useState('');

  const loadPlaylists = useCallback(async () => {
    setLoading(true);
    try {
      const data = await playlistApi.getPlaylists();
      const list = Array.isArray(data) ? data : [];
      setPlaylists(list);
      if (course?.videoId) {
        const preSaved = {};
        list.forEach((pl) => {
          if (pl.items?.some((item) => item.videoId === course.videoId)) {
            preSaved[pl.id] = true;
          }
        });
        setSavedStatus(preSaved);
      } else {
        setSavedStatus({});
      }
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Failed to load playlists.');
    } finally {
      setLoading(false);
    }
  }, [course?.videoId]);

  useEffect(() => {
    if (isOpen) {
      setErrorMsg('');
      loadPlaylists();
    }
  }, [isOpen, loadPlaylists]);

  const handleAddToPlaylist = async (playlistId) => {
    if (!course) return;
    setErrorMsg('');
    try {
      const createdItem = await playlistApi.addItem(playlistId, {
        videoId: course.videoId,
        title: course.title,
        thumbnailUrl: course.thumbnailUrl,
        channelTitle: course.channelTitle,
      });
      setSavedStatus((prev) => ({ ...prev, [playlistId]: true }));
      setPlaylists((prev) =>
        prev.map((pl) =>
          pl.id === playlistId
            ? { ...pl, items: [createdItem, ...(pl.items || [])] }
            : pl
        )
      );
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Could not add course to playlist.');
    }
  };

  const handleCreatePlaylist = async (e) => {
    e.preventDefault();
    if (!newPlaylistName.trim()) return;

    setCreating(true);
    setErrorMsg('');
    try {
      const created = await playlistApi.createPlaylist(newPlaylistName.trim());
      setPlaylists((prev) => [{ ...created, items: created.items || [] }, ...prev]);
      setNewPlaylistName('');
      if (course) {
        await handleAddToPlaylist(created.id);
      }
    } catch (err) {
      setErrorMsg(err.response?.data?.message || 'Failed to create playlist.');
    } finally {
      setCreating(false);
    }
  };

  if (!isOpen) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-surface/80 backdrop-blur-sm p-gutter-md"
      onClick={onClose}
    >
      <div
        className="w-full max-w-md rounded-lg bg-surface-container border border-outline-variant p-gutter-lg flex flex-col gap-gutter-md"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between border-b border-outline-variant pb-gutter-sm">
          <div>
            <h3 className="font-headline text-headline-sm text-on-surface">Save to Playlist</h3>
            {course?.title && (
              <p className="font-body text-body-sm text-on-surface-variant truncate max-w-[300px]">
                {course.title}
              </p>
            )}
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close modal"
            className="inline-flex items-center justify-center w-8 h-8 rounded text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface transition-colors duration-state-change"
          >
            <span className="material-symbols-outlined text-title-md" aria-hidden="true">close</span>
          </button>
        </div>

        {errorMsg && (
          <div className="rounded bg-error/10 border border-error/30 px-gutter-md py-gutter-sm text-error font-body text-body-sm">
            {errorMsg}
          </div>
        )}

        <form className="flex items-center gap-gutter-sm" onSubmit={handleCreatePlaylist}>
          <input
            type="text"
            placeholder="New playlist name..."
            value={newPlaylistName}
            onChange={(e) => setNewPlaylistName(e.target.value)}
            className="flex-1 rounded bg-surface-container-low border border-outline-variant px-gutter-md py-gutter-sm text-body-sm text-on-surface placeholder:text-outline focus:border-primary focus:outline-none focus:ring-0"
          />
          <button
            type="submit"
            disabled={creating || !newPlaylistName.trim()}
            className="inline-flex items-center gap-gutter-xs px-gutter-md py-gutter-sm rounded bg-primary text-on-primary font-label text-label-md hover:bg-highlight disabled:opacity-50 transition-colors duration-state-change shrink-0"
          >
            <span className="material-symbols-outlined text-title-md" aria-hidden="true">create_new_folder</span>
            <span>Create</span>
          </button>
        </form>

        <div className="flex flex-col divide-y divide-outline-variant max-h-64 overflow-y-auto border-t border-outline-variant">
          {loading ? (
            <div className="py-gutter-xl text-center font-mono text-mono-sm text-on-surface-variant">
              Loading playlists...
            </div>
          ) : playlists.length === 0 ? (
            <p className="py-gutter-lg text-center font-body text-body-sm text-on-surface-variant">
              No playlists yet. Create your first one above.
            </p>
          ) : (
            playlists.map((pl) => (
              <div key={pl.id} className="py-gutter-sm flex items-center justify-between gap-gutter-md">
                <div className="min-w-0">
                  <p className="font-title text-title-sm text-on-surface truncate">{pl.name}</p>
                  <p className="font-mono text-mono-sm text-on-surface-variant tabular-nums">
                    {pl.items?.length || 0} courses
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => handleAddToPlaylist(pl.id)}
                  disabled={savedStatus[pl.id]}
                  className={`inline-flex items-center gap-gutter-xs px-gutter-md py-gutter-xs rounded font-label text-label-sm transition-colors duration-state-change shrink-0 ${
                    savedStatus[pl.id]
                      ? 'bg-success-container text-on-success-container border border-success/30'
                      : 'bg-surface-container-high text-on-surface border border-outline-variant hover:border-primary/60 hover:text-primary'
                  }`}
                >
                  <span className="material-symbols-outlined text-body-md" aria-hidden="true">
                    {savedStatus[pl.id] ? 'check' : 'add'}
                  </span>
                  <span>{savedStatus[pl.id] ? 'Saved' : 'Save'}</span>
                </button>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
