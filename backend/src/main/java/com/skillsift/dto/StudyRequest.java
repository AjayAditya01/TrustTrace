package com.skillsift.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class StudyRequest {

    private String videoId;
    private String courseTitle;
    private String channelTitle;
    private String level;

    @NotBlank(message = "Question is required")
    @Size(max = 1000, message = "Question must be under 1000 characters")
    private String question;

    public StudyRequest() {}

    public String getVideoId() { return videoId; }
    public void setVideoId(String videoId) { this.videoId = videoId; }

    public String getCourseTitle() { return courseTitle; }
    public void setCourseTitle(String courseTitle) { this.courseTitle = courseTitle; }

    public String getChannelTitle() { return channelTitle; }
    public void setChannelTitle(String channelTitle) { this.channelTitle = channelTitle; }

    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }

    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }
}
