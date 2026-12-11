package com.skillsift.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "study_sessions", indexes = {
        @Index(name = "idx_study_sessions_user_date", columnList = "user_id, scheduled_date"),
        @Index(name = "idx_study_sessions_plan", columnList = "study_plan_id")
})
public class StudySession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "study_plan_id", nullable = false)
    @JsonIgnore
    private StudyPlan studyPlan;

    @Column(nullable = false, name = "user_id")
    private Long userId;

    @Column(name = "week_number", nullable = false)
    private Integer weekNumber = 1;

    @Column(name = "session_order", nullable = false)
    private Integer sessionOrder = 1;

    @Column(name = "scheduled_date", nullable = false)
    private LocalDate scheduledDate;

    @Column(nullable = false, length = 250)
    private String title;

    @Column(name = "focus_topic", length = 300)
    private String focusTopic;

    @Column(name = "session_type", length = 30)
    private String sessionType = "COURSE_STUDY";

    @Column(name = "video_id", length = 60)
    private String videoId;

    @Column(name = "course_title", length = 300)
    private String courseTitle;

    @Column(name = "channel_title", length = 200)
    private String channelTitle;

    @Column(name = "thumbnail_url", length = 500)
    private String thumbnailUrl;

    @Column(name = "part_label", length = 80)
    private String partLabel;

    @Column(name = "estimated_minutes", nullable = false)
    private Integer estimatedMinutes = 30;

    @Column(name = "duration_estimated")
    private Boolean durationEstimated = false;

    @Column(name = "actual_minutes")
    private Integer actualMinutes;

    @Column(length = 30, nullable = false)
    private String status = "UPCOMING";

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    public StudySession() {}

    public Long getPlanId() {
        return studyPlan != null ? studyPlan.getId() : null;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public StudyPlan getStudyPlan() { return studyPlan; }
    public void setStudyPlan(StudyPlan studyPlan) { this.studyPlan = studyPlan; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public Integer getWeekNumber() { return weekNumber; }
    public void setWeekNumber(Integer weekNumber) { this.weekNumber = weekNumber; }

    public Integer getSessionOrder() { return sessionOrder; }
    public void setSessionOrder(Integer sessionOrder) { this.sessionOrder = sessionOrder; }

    public LocalDate getScheduledDate() { return scheduledDate; }
    public void setScheduledDate(LocalDate scheduledDate) { this.scheduledDate = scheduledDate; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getFocusTopic() { return focusTopic; }
    public void setFocusTopic(String focusTopic) { this.focusTopic = focusTopic; }

    public String getSessionType() { return sessionType; }
    public void setSessionType(String sessionType) { this.sessionType = sessionType; }

    public String getVideoId() { return videoId; }
    public void setVideoId(String videoId) { this.videoId = videoId; }

    public String getCourseTitle() { return courseTitle; }
    public void setCourseTitle(String courseTitle) { this.courseTitle = courseTitle; }

    public String getChannelTitle() { return channelTitle; }
    public void setChannelTitle(String channelTitle) { this.channelTitle = channelTitle; }

    public String getThumbnailUrl() { return thumbnailUrl; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }

    public String getPartLabel() { return partLabel; }
    public void setPartLabel(String partLabel) { this.partLabel = partLabel; }

    public Integer getEstimatedMinutes() { return estimatedMinutes != null ? estimatedMinutes : 30; }
    public void setEstimatedMinutes(Integer estimatedMinutes) { this.estimatedMinutes = estimatedMinutes; }

    public boolean isDurationEstimated() { return Boolean.TRUE.equals(durationEstimated); }
    public void setDurationEstimated(Boolean durationEstimated) { this.durationEstimated = Boolean.TRUE.equals(durationEstimated); }

    public Integer getActualMinutes() { return actualMinutes; }
    public void setActualMinutes(Integer actualMinutes) { this.actualMinutes = actualMinutes; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
}
