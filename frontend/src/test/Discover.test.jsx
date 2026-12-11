import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import Discover from '../pages/Discover';
import { AuthProvider } from '../context/AuthContext';
import { searchApi } from '../api/searchApi';
import { recommendationApi } from '../api/recommendationApi';

vi.mock('../api/searchApi', () => ({
  searchApi: {
    search: vi.fn(),
  },
}));

vi.mock('../api/recommendationApi', () => ({
  recommendationApi: {
    getRecommendations: vi.fn(),
    refreshRecommendations: vi.fn(),
  },
}));

describe('Discover Search & Filtering', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
  });

  it('validates empty search input without calling API', async () => {
    render(
      <AuthProvider>
        <Discover onNavigate={vi.fn()} onWatchCourse={vi.fn()} onSaveCourse={vi.fn()} onAuthClick={vi.fn()} />
      </AuthProvider>
    );

    const user = userEvent.setup();
    await user.click(screen.getByRole('button', { name: 'Search' }));

    expect(screen.getByText('Please enter a topic or course keyword to search.')).toBeInTheDocument();
    expect(searchApi.search).not.toHaveBeenCalled();
  });

  it('searches YouTube courses, applies duration filter, and shows transparent AI fallback notice', async () => {
    searchApi.search.mockResolvedValue([
      {
        videoId: 'shortVid',
        title: 'Quick Intro to Rust',
        channelTitle: 'Channel A',
        views: 10000,
        durationSeconds: 900,
        thumbnailUrl: 'https://example.com/1.jpg',
        level: 'All Levels',
        aiReason: 'Heuristic rank (AI unavailable): Top result.',
        aiGenerated: false,
      },
      {
        videoId: 'longVid',
        title: 'Complete Rust Systems Course',
        channelTitle: 'Channel B',
        views: 90000,
        durationSeconds: 10800,
        thumbnailUrl: 'https://example.com/2.jpg',
        level: 'All Levels',
        aiReason: 'Heuristic rank (AI unavailable): Comprehensive build.',
        aiGenerated: false,
      },
    ]);

    render(
      <AuthProvider>
        <Discover onNavigate={vi.fn()} onWatchCourse={vi.fn()} onSaveCourse={vi.fn()} onAuthClick={vi.fn()} />
      </AuthProvider>
    );

    const user = userEvent.setup();
    await user.type(screen.getByLabelText('Ask TrustTrace AI to find a course'), 'Rust');
    await user.click(screen.getByRole('button', { name: 'Search' }));

    await waitFor(() => {
      expect(searchApi.search).toHaveBeenCalledWith('Rust', 'All', 'en');
    });

    expect(await screen.findByText('Quick Intro to Rust')).toBeInTheDocument();
    expect(screen.getByText('Complete Rust Systems Course')).toBeInTheDocument();
    expect(screen.getByText(/Groq AI ranking was unavailable/i)).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText('Duration'), 'long');
    expect(screen.queryByText('Quick Intro to Rust')).not.toBeInTheDocument();
    expect(screen.getByText('Complete Rust Systems Course')).toBeInTheDocument();
  });

  it('displays API error state with retry option on quota failure', async () => {
    searchApi.search.mockRejectedValue({
      response: { status: 429, data: { message: 'YouTube API daily quota exceeded. Please try again later.' } },
    });

    render(
      <AuthProvider>
        <Discover initialQuery="Python" onNavigate={vi.fn()} onWatchCourse={vi.fn()} onSaveCourse={vi.fn()} onAuthClick={vi.fn()} />
      </AuthProvider>
    );

    expect(await screen.findByText(/YouTube API daily quota exceeded/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Retry' })).toBeInTheDocument();
  });

  it('renders personalized AI recommendation categories when authenticated and triggers add-to-plan', async () => {
    localStorage.setItem('skillsift_token', 'tok');
    localStorage.setItem('skillsift_user', JSON.stringify({ id: 1, name: 'Aarav', email: 'aarav@test.edu' }));

    recommendationApi.getRecommendations.mockResolvedValue({
      aiGenerated: true,
      profileSummary: 'Beginner • Goal: Backend & APIs • 60m/day',
      adaptationSummary: 'Adapted from 1 completed course.',
      categories: [
        {
          id: 'recommended_for_you',
          title: 'Recommended for You',
          subtitle: 'Matched to your backend learning goal',
          courses: [
            {
              videoId: 'rfscVS0vtbw',
              title: 'Python Full Course for Beginners',
              channelTitle: 'freeCodeCamp.org',
              views: 49200000,
              durationSeconds: 15600,
              thumbnailUrl: 'https://example.com/py.jpg',
              level: 'Beginner',
              whyRecommended: 'Matched directly to your Backend & APIs goal.',
              supportsGoal: 'Backend & APIs',
              prerequisites: 'No prior coding experience required',
              estimatedMinutes: 260,
              durationEstimated: false,
              aiGenerated: true,
            },
          ],
        },
      ],
    });

    const onAddToPlan = vi.fn();
    render(
      <AuthProvider>
        <Discover onNavigate={vi.fn()} onWatchCourse={vi.fn()} onSaveCourse={vi.fn()} onAddToPlan={onAddToPlan} onAuthClick={vi.fn()} />
      </AuthProvider>
    );

    expect(await screen.findByText('Recommended for You')).toBeInTheDocument();
    expect(screen.getByText('Matched directly to your Backend & APIs goal.')).toBeInTheDocument();
    expect(screen.getByText(/Prereq: No prior coding experience required/i)).toBeInTheDocument();
    expect(screen.getByText(/Est\. time: ~260m/i)).toBeInTheDocument();

    const user = userEvent.setup();
    await user.click(screen.getAllByRole('button', { name: '+ Add to Study Plan' })[0]);
    expect(onAddToPlan).toHaveBeenCalledWith(expect.objectContaining({ videoId: 'rfscVS0vtbw' }));
  });

  it('handles empty recommendation categories gracefully', async () => {
    localStorage.setItem('skillsift_token', 'tok');
    localStorage.setItem('skillsift_user', JSON.stringify({ id: 1, name: 'Aarav', email: 'aarav@test.edu' }));
    recommendationApi.getRecommendations.mockResolvedValue({ categories: [] });

    render(
      <AuthProvider>
        <Discover onNavigate={vi.fn()} onWatchCourse={vi.fn()} onSaveCourse={vi.fn()} onAuthClick={vi.fn()} />
      </AuthProvider>
    );

    expect(
      await screen.findByText(/Update your learning interests in Profile or watch a course to unlock personalized categories/i)
    ).toBeInTheDocument();
  });
});
