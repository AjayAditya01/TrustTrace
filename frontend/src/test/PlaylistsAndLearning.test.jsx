import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import AddToPlaylistModal from '../components/AddToPlaylistModal';
import MyLearning from '../pages/MyLearning';
import { AuthProvider } from '../context/AuthContext';
import { playlistApi } from '../api/playlistApi';
import { historyApi } from '../api/historyApi';
import { profileApi } from '../api/profileApi';

vi.mock('../api/playlistApi', () => ({
  playlistApi: {
    getPlaylists: vi.fn(),
    createPlaylist: vi.fn(),
    updatePlaylist: vi.fn(),
    deletePlaylist: vi.fn(),
    addItem: vi.fn(),
    removeItem: vi.fn(),
  },
}));

vi.mock('../api/historyApi', () => ({
  historyApi: {
    getHistory: vi.fn(),
    deleteHistoryItem: vi.fn(),
    clearHistory: vi.fn(),
  },
}));

vi.mock('../api/profileApi', () => ({
  profileApi: {
    getProfile: vi.fn(),
  },
}));

describe('Playlists & MyLearning', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.setItem('skillsift_token', 'tok');
    localStorage.setItem('skillsift_user', JSON.stringify({ id: 1, name: 'Sam' }));
    profileApi.getProfile.mockResolvedValue({ id: 1, name: 'Sam', email: 'sam@test.edu' });
  });

  it('AddToPlaylistModal pre-marks already-saved playlists and adds new item', async () => {
    playlistApi.getPlaylists.mockResolvedValue([
      { id: 1, name: 'Existing', items: [{ id: 10, videoId: 'v1' }] },
      { id: 2, name: 'Target', items: [] },
    ]);
    playlistApi.addItem.mockResolvedValue({ id: 11, videoId: 'v1', title: 'Course 1' });

    render(
      <AddToPlaylistModal
        isOpen
        onClose={vi.fn()}
        course={{ videoId: 'v1', title: 'Course 1', thumbnailUrl: 't', channelTitle: 'Ch' }}
      />
    );

    expect(await screen.findByText('Existing')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Saved/i })).toBeDisabled();

    const user = userEvent.setup();
    await user.click(screen.getByRole('button', { name: 'Save' }));

    await waitFor(() => {
      expect(playlistApi.addItem).toHaveBeenCalledWith(2, {
        videoId: 'v1',
        title: 'Course 1',
        thumbnailUrl: 't',
        channelTitle: 'Ch',
      });
    });
  });

  it('MyLearning renames and deletes playlists', async () => {
    playlistApi.getPlaylists.mockResolvedValue([
      { id: 5, name: 'DSA Track', items: [{ id: 50, videoId: 'v9', title: 'Trees', channelTitle: 'Ch' }] },
    ]);
    historyApi.getHistory.mockResolvedValue([]);
    playlistApi.updatePlaylist.mockResolvedValue({
      id: 5,
      name: 'Advanced DSA',
      items: [{ id: 50, videoId: 'v9', title: 'Trees', channelTitle: 'Ch' }],
    });
    playlistApi.deletePlaylist.mockResolvedValue({});
    vi.spyOn(window, 'confirm').mockReturnValue(true);

    render(
      <AuthProvider>
        <MyLearning onNavigate={vi.fn()} onSearch={vi.fn()} onWatchCourse={vi.fn()} onAuthClick={vi.fn()} />
      </AuthProvider>
    );

    expect(await screen.findAllByRole('heading', { name: 'DSA Track', level: 3 })).toHaveLength(2);

    const user = userEvent.setup();
    await user.click(screen.getByRole('button', { name: 'Rename' }));
    const renameInput = screen.getByLabelText('Playlist name');
    await user.clear(renameInput);
    await user.type(renameInput, 'Advanced DSA');
    await user.click(screen.getByRole('button', { name: 'Save' }));

    await waitFor(() => {
      expect(playlistApi.updatePlaylist).toHaveBeenCalledWith(5, 'Advanced DSA');
      expect(screen.getAllByRole('heading', { name: 'Advanced DSA', level: 3 })).toHaveLength(2);
    });

    await user.click(screen.getByRole('button', { name: 'Delete Playlist' }));
    await waitFor(() => {
      expect(playlistApi.deletePlaylist).toHaveBeenCalledWith(5);
      expect(screen.getByText('No playlists yet')).toBeInTheDocument();
    });
  });
});
