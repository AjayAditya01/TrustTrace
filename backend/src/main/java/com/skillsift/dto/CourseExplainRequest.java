package com.skillsift.dto;

import jakarta.validation.constraints.NotBlank;

public class CourseExplainRequest {

    private String videoId;

    @NotBlank(message = "Course title is required")
    private String title;

    private String channelTitle;
    private String level;

    public CourseExplainRequest() {}

    public String getVideoId() { return videoId; }
    public void setVideoId(String videoId) { this.videoId = videoId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getChannelTitle() { return channelTitle; }
    public void setChannelTitle(String channelTitle) { this.channelTitle = channelTitle; }

    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
}
