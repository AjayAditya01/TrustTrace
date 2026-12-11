package com.skillsift.dto;

import jakarta.validation.constraints.NotBlank;

public class ProfileDto {

    private Long id;

    @NotBlank(message = "Name is required")
    private String name;

    private String email;

    private String education;

    private String college;

    private Long playlistCount = 0L;

    private Long historyCount = 0L;

    private LearningPreferencesDto preferences;

    public ProfileDto() {}

    public ProfileDto(Long id, String name, String email, String education, String college, Long playlistCount, Long historyCount) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.education = education;
        this.college = college;
        this.playlistCount = playlistCount != null ? playlistCount : 0L;
        this.historyCount = historyCount != null ? historyCount : 0L;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getEducation() { return education; }
    public void setEducation(String education) { this.education = education; }

    public String getCollege() { return college; }
    public void setCollege(String college) { this.college = college; }

    public Long getPlaylistCount() { return playlistCount != null ? playlistCount : 0L; }
    public void setPlaylistCount(Long playlistCount) { this.playlistCount = playlistCount; }

    public Long getHistoryCount() { return historyCount != null ? historyCount : 0L; }
    public void setHistoryCount(Long historyCount) { this.historyCount = historyCount; }

    public LearningPreferencesDto getPreferences() { return preferences; }
    public void setPreferences(LearningPreferencesDto preferences) { this.preferences = preferences; }
}
