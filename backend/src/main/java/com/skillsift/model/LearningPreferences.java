package com.skillsift.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "learning_preferences", uniqueConstraints = {
        @UniqueConstraint(name = "uk_learning_prefs_user", columnNames = {"user_id"})
})
public class LearningPreferences {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, name = "user_id")
    private Long userId;

    @Column(length = 500)
    private String interests = "";

    @Column(length = 500)
    private String skills = "";

    @Column(name = "skill_level", length = 40)
    private String skillLevel = "Beginner";

    @Column(name = "learning_goal", length = 200)
    private String learningGoal = "Placements & Interviews";

    @Column(name = "preferred_duration", length = 30)
    private String preferredDuration = "any";

    @Column(name = "daily_study_minutes")
    private Integer dailyStudyMinutes = 60;

    @Column(name = "preferred_study_days", length = 60)
    private String preferredStudyDays = "MON,TUE,WED,THU,FRI";

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    public LearningPreferences() {}

    public LearningPreferences(Long userId) {
        this.userId = userId;
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getInterests() { return interests; }
    public void setInterests(String interests) { this.interests = interests; }

    public String getSkills() { return skills; }
    public void setSkills(String skills) { this.skills = skills; }

    public String getSkillLevel() { return skillLevel; }
    public void setSkillLevel(String skillLevel) { this.skillLevel = skillLevel; }

    public String getLearningGoal() { return learningGoal; }
    public void setLearningGoal(String learningGoal) { this.learningGoal = learningGoal; }

    public String getPreferredDuration() { return preferredDuration; }
    public void setPreferredDuration(String preferredDuration) { this.preferredDuration = preferredDuration; }

    public Integer getDailyStudyMinutes() { return dailyStudyMinutes != null ? dailyStudyMinutes : 60; }
    public void setDailyStudyMinutes(Integer dailyStudyMinutes) { this.dailyStudyMinutes = dailyStudyMinutes; }

    public String getPreferredStudyDays() { return preferredStudyDays; }
    public void setPreferredStudyDays(String preferredStudyDays) { this.preferredStudyDays = preferredStudyDays; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
