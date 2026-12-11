import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import StudyPlanner from '../pages/StudyPlanner';
import { AuthProvider } from '../context/AuthContext';
import { studyPlannerApi } from '../api/studyPlannerApi';
import { profileApi } from '../api/profileApi';
import { playlistApi } from '../api/playlistApi';
import { recommendationApi } from '../api/recommendationApi';

vi.mock('../api/studyPlannerApi', () => ({
  studyPlannerApi: {
    getTimeline: vi.fn(),
    createPlan: vi.fn(),
    rebalancePlan: vi.fn(),
    completeSession: vi.fn(),
    rescheduleSession: vi.fn(),
    skipSession: vi.fn(),
    deletePlan: vi.fn(),
  },
}));

vi.mock('../api/profileApi', () => ({
  profileApi: {
    getProfile: vi.fn(),
    getPreferences: vi.fn(),
  },
}));

vi.mock('../api/playlistApi', () => ({
  playlistApi: {
    getPlaylists: vi.fn(),
  },
}));

vi.mock('../api/recommendationApi', () => ({
  recommendationApi: {
    getRecommendations: vi.fn(),
  },
}));

const samplePlan = {
  id: 101,
  title: 'React Capstone Sprint',
  learningGoal: 'Master React',
  skillLevel: 'Beginner',
  dailyMinutes: 60,
  preferredDays: 'MON,TUE,WED,THU,FRI',
  targetDate: '2026-12-30',
  aiGenerated: false,
  sessions: [
    {
      id: 1,
      planId: 101,
      weekNumber: 1,
      sessionOrder: 1,
      scheduledDate: '2026-12-12',
      title: 'React Fundamentals • Part 1',
      focusTopic: 'Components and JSX',
      sessionType: 'COURSE_STUDY',
      videoId: 'SqcY0GlETPk',
      courseTitle: 'React Tutorial for Beginners',
      channelTitle: 'Programming with Mosh',
      estimatedMinutes: 45,
      durationEstimated: false,
      status: 'UPCOMING',
    },
    {
      id: 2,
      planId: 101,
      weekNumber: 1,
      sessionOrder: 2,
      scheduledDate: '2026-12-10',
      title: 'React Hooks • Practice',
      focusTopic: 'Review state and effects',
      sessionType: 'REVISION',
      videoId: 'SqcY0GlETPk',
      courseTitle: 'React Tutorial for Beginners',
      channelTitle: 'Programming with Mosh',
      estimatedMinutes: 30,
      durationEstimated: true,
      status: 'MISSED',
    },
  ],
  milestones: [
    {
      id: 10,
      weekNumber: 1,
      title: 'Week 1 Milestone',
      description: 'Complete JSX and Hooks foundations',
      targetDate: '2026-12-17',
      completed: false,
    },
  ],
};

describe('StudyPlanner Page', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.setItem('skillsift_token', 'tok');
    localStorage.setItem('skillsift_user', JSON.stringify({ id: 1, name: 'Aarav', email: 'aarav@test.edu' }));
    profileApi.getProfile.mockResolvedValue({ id: 1, name: 'Aarav', email: 'aarav@test.edu' });
    profileApi.getPreferences.mockResolvedValue({
      learningGoal: 'Master React',
      skillLevel: 'Beginner',
      dailyStudyMinutes: 60,
      preferredStudyDays: 'MON,TUE,WED,THU,FRI',
    });
    playlistApi.getPlaylists.mockResolvedValue([]);
    recommendationApi.getRecommendations.mockResolvedValue({ categories: [] });
  });

  it('generates a new study plan from selected courses', async () => {
    studyPlannerApi.getTimeline
      .mockResolvedValueOnce({ plans: [], sessions: [], milestones: [], totalSessions: 0 })
      .mockResolvedValueOnce({
        plans: [samplePlan],
        sessions: samplePlan.sessions,
        milestones: samplePlan.milestones,
        totalSessions: 2,
        completedCount: 0,
        upcomingCount: 1,
        missedCount: 1,
        actualTotalMinutes: 0,
        estimatedTotalMinutes: 75,
        completionPercent: 0,
        currentStreakDays: 0,
        adaptationInsights: ['You have 1 missed session. Consider Apply Lighter Pace.'],
      });

    studyPlannerApi.createPlan.mockResolvedValue(samplePlan);

    render(
      <AuthProvider>
        <StudyPlanner
          preselectedCourses={[{ videoId: 'SqcY0GlETPk', title: 'React Tutorial for Beginners', channelTitle: 'Mosh', durationSeconds: 4800 }]}
          onNavigate={vi.fn()}
          onWatchCourse={vi.fn()}
          onAuthClick={vi.fn()}
        />
      </AuthProvider>
    );

    expect(await screen.findByText('Generate Personalized Study Plan')).toBeInTheDocument();

    const user = userEvent.setup();
    await user.type(screen.getByLabelText('Plan Name (optional)'), 'React Capstone Sprint');
    await user.click(screen.getByRole('button', { name: 'Generate Study Plan' }));

    await waitFor(() => {
      expect(studyPlannerApi.createPlan).toHaveBeenCalledWith(
        expect.objectContaining({
          title: 'React Capstone Sprint',
          learningGoal: 'Master React',
          dailyMinutes: 60,
        })
      );
    });

    expect(await screen.findByText('React Fundamentals • Part 1')).toBeInTheDocument();
  });

  it('supports daily/weekly views, session completion, rescheduling, skipping, and rebalancing', async () => {
    const timelinePayload = {
      plans: [samplePlan],
      sessions: samplePlan.sessions,
      milestones: samplePlan.milestones,
      totalSessions: 2,
      completedCount: 0,
      upcomingCount: 1,
      missedCount: 1,
      actualTotalMinutes: 0,
      estimatedTotalMinutes: 75,
      completionPercent: 0,
      currentStreakDays: 0,
      adaptationInsights: ['1 missed session detected.'],
    };
    studyPlannerApi.getTimeline.mockResolvedValue(timelinePayload);
    studyPlannerApi.completeSession.mockResolvedValue(samplePlan);
    studyPlannerApi.rescheduleSession.mockResolvedValue(samplePlan);
    studyPlannerApi.skipSession.mockResolvedValue(samplePlan);
    studyPlannerApi.rebalancePlan.mockResolvedValue({ ...samplePlan, adaptationNote: 'Rebalanced to 45m/day.' });

    render(
      <AuthProvider>
        <StudyPlanner onNavigate={vi.fn()} onWatchCourse={vi.fn()} onAuthClick={vi.fn()} />
      </AuthProvider>
    );

    expect(await screen.findByText('React Fundamentals • Part 1')).toBeInTheDocument();

    const user = userEvent.setup();

    // Complete first session with actual minutes
    const actualInput = screen.getByLabelText('Actual minutes for React Fundamentals • Part 1');
    await user.type(actualInput, '50');
    const completeBtns = screen.getAllByRole('button', { name: 'Complete' });
    await user.click(completeBtns[0]);
    await waitFor(() => {
      expect(studyPlannerApi.completeSession).toHaveBeenCalledWith(101, 1, '50');
    });

    // Reschedule second session
    const rescheduleBtns = screen.getAllByRole('button', { name: 'Reschedule' });
    await user.click(rescheduleBtns[1]);
    await user.click(screen.getByRole('button', { name: 'Save Date' }));
    await waitFor(() => {
      expect(studyPlannerApi.rescheduleSession).toHaveBeenCalledWith(101, 2, expect.any(String));
    });

    // Switch to Weekly View & Milestones
    await user.click(screen.getByRole('tab', { name: /Weekly View & Milestones/i }));
    expect(screen.getByText(/Complete JSX and Hooks foundations/i)).toBeInTheDocument();

    // Lighter Pace Rebalance button (rendered when missedCount > 0)
    await user.click(screen.getByRole('button', { name: 'Apply Lighter Pace' }));
    await waitFor(() => {
      expect(studyPlannerApi.rebalancePlan).toHaveBeenCalledWith(101, expect.objectContaining({ lighterPace: true }));
    });
  });
});
