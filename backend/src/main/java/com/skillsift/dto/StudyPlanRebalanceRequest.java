package com.skillsift.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.time.LocalDate;

public class StudyPlanRebalanceRequest {

    @Min(value = 15, message = "Daily study time must be at least 15 minutes")
    @Max(value = 480, message = "Daily study time cannot exceed 480 minutes")
    private Integer dailyMinutes;

    private String preferredDays;
    private LocalDate targetDate;
    private Boolean lighterPace = false;

    public StudyPlanRebalanceRequest() {}

    public Integer getDailyMinutes() { return dailyMinutes; }
    public void setDailyMinutes(Integer dailyMinutes) { this.dailyMinutes = dailyMinutes; }

    public String getPreferredDays() { return preferredDays; }
    public void setPreferredDays(String preferredDays) { this.preferredDays = preferredDays; }

    public LocalDate getTargetDate() { return targetDate; }
    public void setTargetDate(LocalDate targetDate) { this.targetDate = targetDate; }

    public boolean isLighterPace() { return Boolean.TRUE.equals(lighterPace); }
    public void setLighterPace(Boolean lighterPace) { this.lighterPace = Boolean.TRUE.equals(lighterPace); }
}
