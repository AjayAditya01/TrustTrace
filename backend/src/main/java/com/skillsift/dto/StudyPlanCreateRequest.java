package com.skillsift.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.time.LocalDate;
import java.util.List;

public class StudyPlanCreateRequest {

    private String title;

    @NotBlank(message = "Learning goal is required")
    private String learningGoal;

    private String skillLevel = "Beginner";

    @Min(value = 15, message = "Daily study time must be at least 15 minutes")
    @Max(value = 480, message = "Daily study time cannot exceed 480 minutes")
    private Integer dailyMinutes = 60;

    private String preferredDays = "MON,TUE,WED,THU,FRI";

    private LocalDate startDate;

    private LocalDate targetDate;

    @NotEmpty(message = "Select at least one course for your study plan")
    @Valid
    private List<StudyCourseInputDto> courses;

    public StudyPlanCreateRequest() {}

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

    public List<StudyCourseInputDto> getCourses() { return courses; }
    public void setCourses(List<StudyCourseInputDto> courses) { this.courses = courses; }
}
