import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import Profile from '../pages/Profile';
import { AuthProvider } from '../context/AuthContext';
import { profileApi } from '../api/profileApi';

vi.mock('../api/profileApi', () => ({
  profileApi: {
    getProfile: vi.fn(),
    updateProfile: vi.fn(),
    getPreferences: vi.fn(),
    updatePreferences: vi.fn(),
  },
}));

describe('Profile Page', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.setItem('skillsift_token', 'tok');
    localStorage.setItem('skillsift_user', JSON.stringify({ id: 1, name: 'Priya', email: 'priya@test.edu' }));
  });

  it('displays real stats and updates profile + localStorage user', async () => {
    profileApi.getProfile.mockResolvedValue({
      id: 1,
      name: 'Priya',
      email: 'priya@test.edu',
      education: 'B.Tech',
      college: 'NIT',
      playlistCount: 4,
      historyCount: 9,
    });
    profileApi.updateProfile.mockResolvedValue({
      id: 1,
      name: 'Priya Sharma',
      email: 'priya@test.edu',
      education: 'M.Tech AI',
      college: 'IITB',
      playlistCount: 4,
      historyCount: 9,
    });

    render(
      <AuthProvider>
        <Profile onNavigate={vi.fn()} onSearch={vi.fn()} onAuthClick={vi.fn()} />
      </AuthProvider>
    );

    expect(await screen.findByText('4')).toBeInTheDocument();
    expect(screen.getByText('9')).toBeInTheDocument();

    const user = userEvent.setup();
    await user.click(screen.getByRole('button', { name: 'Edit Profile' }));
    const nameInput = screen.getByDisplayValue('Priya');
    await user.clear(nameInput);
    await user.type(nameInput, 'Priya Sharma');
    await user.click(screen.getByRole('button', { name: 'Save Changes' }));

    await waitFor(() => {
      expect(profileApi.updateProfile).toHaveBeenCalled();
      expect(screen.getByText('Profile updated successfully.')).toBeInTheDocument();
    });
    expect(JSON.parse(localStorage.getItem('skillsift_user')).name).toBe('Priya Sharma');
  });

  it('saves learning interests, skill level, goal, and daily study availability', async () => {
    profileApi.getProfile.mockResolvedValue({
      id: 1,
      name: 'Priya',
      email: 'priya@test.edu',
      education: 'B.Tech',
      college: 'NIT',
      playlistCount: 2,
      historyCount: 3,
      preferences: {
        interests: 'Python',
        skills: 'Git',
        skillLevel: 'Beginner',
        learningGoal: 'Placements & Interviews',
        preferredDuration: 'medium',
        dailyStudyMinutes: 60,
        preferredStudyDays: 'MON,TUE,WED,THU,FRI',
      },
    });
    profileApi.updatePreferences.mockResolvedValue({
      interests: 'Python, Distributed Systems',
      skills: 'Git, SQL',
      skillLevel: 'Intermediate',
      learningGoal: 'Backend & APIs',
      preferredDuration: 'medium',
      dailyStudyMinutes: 45,
      preferredStudyDays: 'MON,TUE,WED,THU,FRI',
    });

    render(
      <AuthProvider>
        <Profile onNavigate={vi.fn()} onSearch={vi.fn()} onAuthClick={vi.fn()} />
      </AuthProvider>
    );

    const interestsInput = await screen.findByLabelText('Learning Interests (comma-separated)');
    const user = userEvent.setup();
    await user.clear(interestsInput);
    await user.type(interestsInput, 'Python, Distributed Systems');
    await user.selectOptions(screen.getByLabelText('Skill Level'), 'Intermediate');
    const dailyInput = screen.getByLabelText('Daily Available Study Time (minutes)');
    await user.clear(dailyInput);
    await user.type(dailyInput, '45');
    await user.click(screen.getByRole('button', { name: 'Save Learning Preferences' }));

    await waitFor(() => {
      expect(profileApi.updatePreferences).toHaveBeenCalledWith(
        expect.objectContaining({
          interests: 'Python, Distributed Systems',
          skillLevel: 'Intermediate',
          dailyStudyMinutes: 45,
        })
      );
      expect(screen.getByText(/Learning preferences saved/i)).toBeInTheDocument();
    });
  });
});
