package com.skillsift.dto;

public class RecommendedCourseDto {

    private String videoId;
    private String title;
    private String channelTitle;
    private String thumbnailUrl;
    private Long views;
    private Long durationSeconds;
    private Boolean durationEstimated = false;
    private Integer estimatedMinutes;
    private String level;
    private String language;
    private String category;
    private String source;
    private String whyRecommended;
    private String supportsGoal;
    private String prerequisites;
    private String adaptationSignal;
    private Boolean aiGenerated = false;

    public RecommendedCourseDto() {}

    public String getVideoId() { return videoId; }
    public void setVideoId(String videoId) { this.videoId = videoId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getChannelTitle() { return channelTitle; }
    public void setChannelTitle(String channelTitle) { this.channelTitle = channelTitle; }

    public String getThumbnailUrl() { return thumbnailUrl; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }

    public Long getViews() { return views; }
    public void setViews(Long views) { this.views = views; }

    public Long getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(Long durationSeconds) { this.durationSeconds = durationSeconds; }

    public boolean isDurationEstimated() { return Boolean.TRUE.equals(durationEstimated); }
    public void setDurationEstimated(Boolean durationEstimated) { this.durationEstimated = Boolean.TRUE.equals(durationEstimated); }

    public Integer getEstimatedMinutes() { return estimatedMinutes; }
    public void setEstimatedMinutes(Integer estimatedMinutes) { this.estimatedMinutes = estimatedMinutes; }

    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public String getWhyRecommended() { return whyRecommended; }
    public void setWhyRecommended(String whyRecommended) { this.whyRecommended = whyRecommended; }

    public String getSupportsGoal() { return supportsGoal; }
    public void setSupportsGoal(String supportsGoal) { this.supportsGoal = supportsGoal; }

    public String getPrerequisites() { return prerequisites; }
    public void setPrerequisites(String prerequisites) { this.prerequisites = prerequisites; }

    public String getAdaptationSignal() { return adaptationSignal; }
    public void setAdaptationSignal(String adaptationSignal) { this.adaptationSignal = adaptationSignal; }

    public boolean isAiGenerated() { return Boolean.TRUE.equals(aiGenerated); }
    public void setAiGenerated(Boolean aiGenerated) { this.aiGenerated = Boolean.TRUE.equals(aiGenerated); }
}
