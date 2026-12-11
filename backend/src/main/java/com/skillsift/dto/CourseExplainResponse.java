package com.skillsift.dto;

public class CourseExplainResponse {

    private String videoId;
    private String explanation;
    private boolean aiGenerated;

    public CourseExplainResponse() {}

    public CourseExplainResponse(String videoId, String explanation, boolean aiGenerated) {
        this.videoId = videoId;
        this.explanation = explanation;
        this.aiGenerated = aiGenerated;
    }

    public String getVideoId() { return videoId; }
    public void setVideoId(String videoId) { this.videoId = videoId; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }

    public boolean isAiGenerated() { return aiGenerated; }
    public void setAiGenerated(boolean aiGenerated) { this.aiGenerated = aiGenerated; }
}
