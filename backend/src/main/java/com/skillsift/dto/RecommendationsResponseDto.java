package com.skillsift.dto;

import java.util.List;

public class RecommendationsResponseDto {

    private boolean aiGenerated;
    private String fallbackReason;
    private String profileSummary;
    private String adaptationSummary;
    private List<RecommendationCategoryDto> categories;

    public RecommendationsResponseDto() {}

    public boolean isAiGenerated() { return aiGenerated; }
    public void setAiGenerated(boolean aiGenerated) { this.aiGenerated = aiGenerated; }

    public String getFallbackReason() { return fallbackReason; }
    public void setFallbackReason(String fallbackReason) { this.fallbackReason = fallbackReason; }

    public String getProfileSummary() { return profileSummary; }
    public void setProfileSummary(String profileSummary) { this.profileSummary = profileSummary; }

    public String getAdaptationSummary() { return adaptationSummary; }
    public void setAdaptationSummary(String adaptationSummary) { this.adaptationSummary = adaptationSummary; }

    public List<RecommendationCategoryDto> getCategories() { return categories; }
    public void setCategories(List<RecommendationCategoryDto> categories) { this.categories = categories; }
}
