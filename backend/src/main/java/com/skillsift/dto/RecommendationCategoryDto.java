package com.skillsift.dto;

import java.util.List;

public class RecommendationCategoryDto {

    private String id;
    private String title;
    private String subtitle;
    private List<RecommendedCourseDto> courses;

    public RecommendationCategoryDto() {}

    public RecommendationCategoryDto(String id, String title, String subtitle, List<RecommendedCourseDto> courses) {
        this.id = id;
        this.title = title;
        this.subtitle = subtitle;
        this.courses = courses;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getSubtitle() { return subtitle; }
    public void setSubtitle(String subtitle) { this.subtitle = subtitle; }

    public List<RecommendedCourseDto> getCourses() { return courses; }
    public void setCourses(List<RecommendedCourseDto> courses) { this.courses = courses; }
}
