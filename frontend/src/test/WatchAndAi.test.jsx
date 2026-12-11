import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import Watch from '../pages/Watch';
import AiAssistant from '../pages/AiAssistant';
import { AuthProvider } from '../context/AuthContext';
import { historyApi } from '../api/historyApi';
import { profileApi } from '../api/profileApi';
import { aiApi } from '../api/aiApi';

vi.mock('../api/historyApi', () => ({
  historyApi: {
    recordWatch: vi.fn(),
    setCompleted: vi.fn(),
  },
}));

vi.mock('../api/profileApi', () => ({
  profileApi: {
    getProfile: vi.fn(),
    getNote: vi.fn(),
    saveNote: vi.fn(),
    deleteNote: vi.fn(),
  },
}));

vi.mock('../api/aiApi', () => ({
  aiApi: {
    askStudyAssistant: vi.fn(),
    explainCourse: vi.fn(),
  },
}));

describe('Watch Notes & Groq AI Assistant', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.setItem('skillsift_token', 'tok');
    localStorage.setItem('skillsift_user', JSON.stringify({ id: 1, name: 'Sam' }));
    profileApi.getProfile.mockResolvedValue({ id: 1, name: 'Sam', email: 'sam@test.edu' });
  });

  it('Watch records history, toggles completion, saves and deletes notes, and fetches AI explanation', async () => {
    historyApi.recordWatch.mockResolvedValue({ id: 1, videoId: 'vidA', completed: false });
    historyApi.setCompleted.mockResolvedValue({ id: 1, videoId: 'vidA', completed: true });
    profileApi.getNote.mockResolvedValue('10:00 - Initial note');
    profileApi.saveNote.mockResolvedValue({ status: 'saved' });
    profileApi.deleteNote.mockResolvedValue({});
    aiApi.explainCourse.mockResolvedValue({
      videoId: 'vidA',
      explanation: 'Great systems foundation course.',
      aiGenerated: true,
    });

    render(
      <AuthProvider>
        <Watch
          course={{ videoId: 'vidA', title: 'OS Internals', channelTitle: 'Prof X', level: 'Intermediate' }}
          onBack={vi.fn()}
          onSave={vi.fn()}
          onNavigate={vi.fn()}
          onWatchCourse={vi.fn()}
          onOpenAssistant={vi.fn()}
          onAuthClick={vi.fn()}
        />
      </AuthProvider>
    );

    expect(await screen.findAllByText('Great systems foundation course.')).not.toHaveLength(0);

    const user = userEvent.setup();
    await user.click(screen.getByRole('button', { name: /Mark Complete/i }));
    await waitFor(() => {
      expect(historyApi.setCompleted).toHaveBeenCalledWith('vidA', true);
      expect(screen.getByRole('button', { name: /Completed/i })).toBeInTheDocument();
    });

    await user.click(screen.getByRole('tab', { name: /Notes/i }));
    const editor = await screen.findByLabelText(/Study notes & timestamps/i);
    expect(editor).toHaveValue('10:00 - Initial note');

    await user.type(editor, '\n20:00 - Virtual memory');
    await user.click(screen.getByRole('button', { name: 'Save Study Notes' }));
    await waitFor(() => {
      expect(profileApi.saveNote).toHaveBeenCalledWith('vidA', '10:00 - Initial note\n20:00 - Virtual memory');
    });

    await user.click(screen.getByRole('button', { name: 'Clear' }));
    await waitFor(() => {
      expect(profileApi.deleteNote).toHaveBeenCalledWith('vidA');
      expect(editor).toHaveValue('');
    });
  });

  it('AiAssistant calls Groq backend and shows honest error when Groq fails', async () => {
    profileApi.getNote.mockResolvedValue('');
    aiApi.askStudyAssistant.mockResolvedValueOnce({
      ref: 'Backprop',
      body: 'Chain rule propagates error backward.',
      code: 'dL/dw = dL/dy * dy/dw',
      followUps: ['What about vanishing gradients?'],
    });

    render(
      <AuthProvider>
        <AiAssistant
          activeCourse={{ videoId: 'nn1', title: 'Neural Nets', channelTitle: '3B1B', level: 'Intermediate' }}
          onNavigate={vi.fn()}
          onSearch={vi.fn()}
          onWatchCourse={vi.fn()}
          onAuthClick={vi.fn()}
        />
      </AuthProvider>
    );

    const user = userEvent.setup();
    const input = screen.getByLabelText('Ask a question about this course');
    await user.type(input, 'Explain backprop');
    await user.click(screen.getByRole('button', { name: 'Send' }));

    expect(await screen.findByText('Chain rule propagates error backward.')).toBeInTheDocument();
    expect(aiApi.askStudyAssistant).toHaveBeenCalledWith({
      videoId: 'nn1',
      courseTitle: 'Neural Nets',
      channelTitle: '3B1B',
      level: 'Intermediate',
      question: 'Explain backprop',
    });

    aiApi.askStudyAssistant.mockRejectedValueOnce({
      response: { status: 429, data: { message: 'Groq AI rate limit reached.' } },
    });
    await user.type(input, 'Another question');
    await user.click(screen.getByRole('button', { name: 'Send' }));
    expect(await screen.findByText('Groq AI rate limit reached.')).toBeInTheDocument();
  });
});
