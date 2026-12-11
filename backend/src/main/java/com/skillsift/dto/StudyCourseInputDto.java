package com.skillsift.dto;

import jakarta.validation.constraints.NotBlank;

public class StudyCourseInputDto {

    private String videoId;

    @NotBlank(message = "Course title is required")
    private String title;

    private String channelTitle;
    private String thumbnailUrl;
    private Long durationSeconds;

    public StudyCourseInputDto() {}

    public String getVideoId() { return videoId; }
    public void setVideoId(String videoId) { this.videoId = videoId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getChannelTitle() { return channelTitle; }
    public void setChannelTitle(String channelTitle) { this.channelTitle = channelTitle; }

    public String getThumbnailUrl() { return thumbnailUrl; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }

    public Long getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(Long durationSeconds) { this.durationSeconds = durationSeconds; }
}
