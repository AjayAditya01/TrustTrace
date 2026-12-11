package com.skillsift.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public class LearningPreferencesDto {

    private String interests = "";
    private String skills = "";
    private String skillLevel = "Beginner";
    private String learningGoal = "Placements & Interviews";
    private String preferredDuration = "any";

    @Min(value = 15, message = "Daily study time must be at least 15 minutes")
    @Max(value = 480, message = "Daily study time cannot exceed 480 minutes")
    private Integer dailyStudyMinutes = 60;

    private String preferredStudyDays = "MON,TUE,WED,THU,FRI";

    public LearningPreferencesDto() {}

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
}
