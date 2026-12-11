package com.skillsift.dto;

import com.skillsift.model.LearningMilestone;
import com.skillsift.model.StudyPlan;
import com.skillsift.model.StudySession;

import java.util.List;

public class StudyTimelineDto {

    private List<StudyPlan> plans;
    private List<StudySession> sessions;
    private List<LearningMilestone> milestones;
    private int totalSessions;
    private int completedCount;
    private int upcomingCount;
    private int missedCount;
    private int skippedCount;
    private int estimatedTotalMinutes;
    private int actualTotalMinutes;
    private int completedEstimatedMinutes;
    private int completionPercent;
    private int currentStreakDays;
    private List<String> adaptationInsights;

    public StudyTimelineDto() {}

    public List<StudyPlan> getPlans() { return plans; }
    public void setPlans(List<StudyPlan> plans) { this.plans = plans; }

    public List<StudySession> getSessions() { return sessions; }
    public void setSessions(List<StudySession> sessions) { this.sessions = sessions; }

    public List<LearningMilestone> getMilestones() { return milestones; }
    public void setMilestones(List<LearningMilestone> milestones) { this.milestones = milestones; }

    public int getTotalSessions() { return totalSessions; }
    public void setTotalSessions(int totalSessions) { this.totalSessions = totalSessions; }

    public int getCompletedCount() { return completedCount; }
    public void setCompletedCount(int completedCount) { this.completedCount = completedCount; }

    public int getUpcomingCount() { return upcomingCount; }
    public void setUpcomingCount(int upcomingCount) { this.upcomingCount = upcomingCount; }

    public int getMissedCount() { return missedCount; }
    public void setMissedCount(int missedCount) { this.missedCount = missedCount; }

    public int getSkippedCount() { return skippedCount; }
    public void setSkippedCount(int skippedCount) { this.skippedCount = skippedCount; }

    public int getEstimatedTotalMinutes() { return estimatedTotalMinutes; }
    public void setEstimatedTotalMinutes(int estimatedTotalMinutes) { this.estimatedTotalMinutes = estimatedTotalMinutes; }

    public int getActualTotalMinutes() { return actualTotalMinutes; }
    public void setActualTotalMinutes(int actualTotalMinutes) { this.actualTotalMinutes = actualTotalMinutes; }

    public int getCompletedEstimatedMinutes() { return completedEstimatedMinutes; }
    public void setCompletedEstimatedMinutes(int completedEstimatedMinutes) { this.completedEstimatedMinutes = completedEstimatedMinutes; }

    public int getCompletionPercent() { return completionPercent; }
    public void setCompletionPercent(int completionPercent) { this.completionPercent = completionPercent; }

    public int getCurrentStreakDays() { return currentStreakDays; }
    public void setCurrentStreakDays(int currentStreakDays) { this.currentStreakDays = currentStreakDays; }

    public List<String> getAdaptationInsights() { return adaptationInsights; }
    public void setAdaptationInsights(List<String> adaptationInsights) { this.adaptationInsights = adaptationInsights; }
}
