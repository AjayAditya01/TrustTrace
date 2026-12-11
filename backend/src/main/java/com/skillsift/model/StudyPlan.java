package com.skillsift.model;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "study_plans", indexes = {
        @Index(name = "idx_study_plans_user", columnList = "user_id")
})
public class StudyPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, name = "user_id")
    private Long userId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "learning_goal", length = 200)
    private String learningGoal;

    @Column(name = "skill_level", length = 40)
    private String skillLevel = "Beginner";

    @Column(name = "daily_minutes", nullable = false)
    private Integer dailyMinutes = 60;

    @Column(name = "preferred_days", length = 60)
    private String preferredDays = "MON,TUE,WED,THU,FRI";

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "target_date", nullable = false)
    private LocalDate targetDate;

    @Column(length = 30)
    private String status = "ACTIVE";

    @Column(name = "ai_generated")
    private Boolean aiGenerated = false;

    @Column(name = "adaptation_note", length = 500)
    private String adaptationNote;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    @OneToMany(mappedBy = "studyPlan", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 20)
    @OrderBy("scheduledDate ASC, sessionOrder ASC")
    private List<StudySession> sessions = new ArrayList<>();

    @OneToMany(mappedBy = "studyPlan", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 20)
    @OrderBy("targetDate ASC, milestoneOrder ASC")
    private List<LearningMilestone> milestones = new ArrayList<>();

    public StudyPlan() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getLearningGoal() { return learningGoal; }
    public void setLearningGoal(String learningGoal) { this.learningGoal = learningGoal; }

    public String getSkillLevel() { return skillLevel; }
    public void setSkillLevel(String skillLevel) { this.skillLevel = skillLevel; }

    public Integer getDailyMinutes() { return dailyMinutes != null ? dailyMinutes : 60; }
    public void setDailyMinutes(Integer dailyMinutes) { this.dailyMinutes = dailyMinutes; }

    public String getPreferredDays() { return preferredDays; }
    public void setPreferredDays(String preferredDays) { this.preferredDays = preferredDays; }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getTargetDate() { return targetDate; }
    public void setTargetDate(LocalDate targetDate) { this.targetDate = targetDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public boolean isAiGenerated() { return Boolean.TRUE.equals(aiGenerated); }
    public void setAiGenerated(Boolean aiGenerated) { this.aiGenerated = Boolean.TRUE.equals(aiGenerated); }

    public String getAdaptationNote() { return adaptationNote; }
    public void setAdaptationNote(String adaptationNote) { this.adaptationNote = adaptationNote; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<StudySession> getSessions() { return sessions; }
    public void setSessions(List<StudySession> sessions) { this.sessions = sessions; }

    public List<LearningMilestone> getMilestones() { return milestones; }
    public void setMilestones(List<LearningMilestone> milestones) { this.milestones = milestones; }
}
