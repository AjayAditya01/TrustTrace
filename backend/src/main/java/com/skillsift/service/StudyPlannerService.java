package com.skillsift.service;

import com.skillsift.client.GroqClient;
import com.skillsift.dto.*;
import com.skillsift.exception.ApiException;
import com.skillsift.model.*;
import com.skillsift.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class StudyPlannerService {

    private final StudyPlanRepository studyPlanRepository;
    private final StudySessionRepository studySessionRepository;
    private final UserRepository userRepository;
    private final WatchHistoryRepository watchHistoryRepository;
    private final RecommendationService recommendationService;
    private final GroqClient groqClient;

    public StudyPlannerService(
            StudyPlanRepository studyPlanRepository,
            StudySessionRepository studySessionRepository,
            UserRepository userRepository,
            WatchHistoryRepository watchHistoryRepository,
            RecommendationService recommendationService,
            GroqClient groqClient) {
        this.studyPlanRepository = studyPlanRepository;
        this.studySessionRepository = studySessionRepository;
        this.userRepository = userRepository;
        this.watchHistoryRepository = watchHistoryRepository;
        this.recommendationService = recommendationService;
        this.groqClient = groqClient;
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ApiException(404, "User not found"));
    }

    private StudyPlan getOwnedPlan(Long userId, Long planId) {
        StudyPlan plan = studyPlanRepository.findById(planId)
                .orElseThrow(() -> new ApiException(404, "Study plan not found"));
        if (!plan.getUserId().equals(userId)) {
            throw new ApiException(403, "Access denied to this study plan");
        }
        return plan;
    }

    private void syncMissedSessions(Long userId) {
        List<StudySession> overdue = studySessionRepository
                .findByUserIdAndStatusAndScheduledDateBefore(userId, "UPCOMING", LocalDate.now());
        if (!overdue.isEmpty()) {
            for (StudySession s : overdue) {
                s.setStatus("MISSED");
            }
            studySessionRepository.saveAll(overdue);
        }
    }

    @Transactional
    public List<StudyPlan> getPlans(String email) {
        User user = getUserByEmail(email);
        syncMissedSessions(user.getId());
        List<StudyPlan> plans = studyPlanRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        for (StudyPlan plan : plans) {
            plan.getSessions().size();
            plan.getMilestones().size();
        }
        return plans;
    }

    @Transactional
    public StudyPlan getPlan(String email, Long planId) {
        User user = getUserByEmail(email);
        syncMissedSessions(user.getId());
        StudyPlan plan = getOwnedPlan(user.getId(), planId);
        plan.getSessions().size();
        plan.getMilestones().size();
        return plan;
    }

    @Transactional
    public StudyTimelineDto getTimeline(String email) {
        User user = getUserByEmail(email);
        syncMissedSessions(user.getId());
        List<StudyPlan> plans = studyPlanRepository.findByUserIdOrderByCreatedAtDesc(user.getId());

        List<StudySession> allSessions = new ArrayList<>();
        List<LearningMilestone> allMilestones = new ArrayList<>();
        for (StudyPlan plan : plans) {
            plan.getSessions().size();
            plan.getMilestones().size();
            allSessions.addAll(plan.getSessions());
            allMilestones.addAll(plan.getMilestones());
        }

        allSessions.sort(Comparator.comparing(StudySession::getScheduledDate)
                .thenComparing(StudySession::getSessionOrder));
        allMilestones.sort(Comparator.comparing(LearningMilestone::getTargetDate)
                .thenComparing(LearningMilestone::getMilestoneOrder));

        int completed = 0;
        int upcoming = 0;
        int missed = 0;
        int skipped = 0;
        int estTotal = 0;
        int actualTotal = 0;
        int completedEst = 0;
        int overtimeCount = 0;

        for (StudySession s : allSessions) {
            int est = s.getEstimatedMinutes();
            estTotal += est;
            switch (s.getStatus()) {
                case "COMPLETED" -> {
                    completed++;
                    completedEst += est;
                    int actual = s.getActualMinutes() != null ? s.getActualMinutes() : est;
                    actualTotal += actual;
                    if (actual > est * 1.4) overtimeCount++;
                }
                case "MISSED" -> missed++;
                case "SKIPPED" -> skipped++;
                default -> upcoming++;
            }
        }

        int activeDenom = Math.max(1, completed + upcoming + missed);
        int completionPercent = allSessions.isEmpty() ? 0 : Math.min(100, Math.round((completed * 100f) / activeDenom));
        int streak = computeStreakDays(allSessions);
        List<String> insights = buildAdaptationInsights(completed, missed, skipped, overtimeCount, completedEst, actualTotal);

        StudyTimelineDto dto = new StudyTimelineDto();
        dto.setPlans(plans);
        dto.setSessions(allSessions);
        dto.setMilestones(allMilestones);
        dto.setTotalSessions(allSessions.size());
        dto.setCompletedCount(completed);
        dto.setUpcomingCount(upcoming);
        dto.setMissedCount(missed);
        dto.setSkippedCount(skipped);
        dto.setEstimatedTotalMinutes(estTotal);
        dto.setActualTotalMinutes(actualTotal);
        dto.setCompletedEstimatedMinutes(completedEst);
        dto.setCompletionPercent(completionPercent);
        dto.setCurrentStreakDays(streak);
        dto.setAdaptationInsights(insights);
        return dto;
    }

    @Transactional
    public StudyPlan createPlan(String email, StudyPlanCreateRequest request) {
        User user = getUserByEmail(email);

        LocalDate start = request.getStartDate() != null ? request.getStartDate() : LocalDate.now();
        if (start.isBefore(LocalDate.now().minusDays(7))) {
            throw new ApiException(400, "Start date cannot be more than 7 days in the past");
        }
        LocalDate target = request.getTargetDate() != null ? request.getTargetDate() : start.plusDays(21);
        if (target.isBefore(start)) {
            throw new ApiException(400, "Target completion date cannot be before start date");
        }

        int dailyMinutes = Math.max(15, Math.min(480, request.getDailyMinutes()));
        String preferredDaysStr = normalizePreferredDays(request.getPreferredDays());
        Set<DayOfWeek> allowedDays = parseDaySet(preferredDaysStr);

        StudyPlan plan = new StudyPlan();
        plan.setUserId(user.getId());
        String planTitle = (request.getTitle() != null && !request.getTitle().isBlank())
                ? request.getTitle().trim()
                : request.getLearningGoal().trim() + " Study Plan";
        plan.setTitle(planTitle);
        plan.setLearningGoal(request.getLearningGoal().trim());
        plan.setSkillLevel(request.getSkillLevel() != null && !request.getSkillLevel().isBlank()
                ? request.getSkillLevel().trim()
                : "Beginner");
        plan.setDailyMinutes(dailyMinutes);
        plan.setPreferredDays(preferredDaysStr);
        plan.setStartDate(start);
        plan.setTargetDate(target);
        plan.setStatus("ACTIVE");
        plan.setCreatedAt(LocalDateTime.now());
        plan.setUpdatedAt(LocalDateTime.now());

        // 1. Decompose selected courses into bounded sessions (each <= dailyMinutes) + revision sessions
        List<StudySession> rawSessions = buildCourseSessions(user.getId(), plan, request.getCourses(), dailyMinutes);

        // 2. Optionally enrich session titles & focus topics via Groq (strictly grounded)
        List<Map<String, Object>> skeletons = rawSessions.stream()
                .limit(25)
                .map(s -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("sessionOrder", s.getSessionOrder());
                    m.put("courseTitle", s.getCourseTitle());
                    m.put("partLabel", s.getPartLabel());
                    m.put("sessionType", s.getSessionType());
                    m.put("estimatedMinutes", s.getEstimatedMinutes());
                    return m;
                })
                .toList();

        GroqClient.StudyLabelResult labelResult = groqClient.generateStudySessionFocusLabels(
                plan.getLearningGoal(), plan.getSkillLevel(), skeletons);
        plan.setAiGenerated(labelResult.aiGenerated());
        for (StudySession s : rawSessions) {
            GroqClient.SessionLabel lbl = labelResult.labels().get(s.getSessionOrder());
            if (lbl != null) {
                s.setTitle(lbl.title());
                if (!lbl.focusTopic().isBlank()) {
                    s.setFocusTopic(lbl.focusTopic());
                }
            }
        }

        // 3. Assign dates respecting dailyMinutes capacity and preferredDays (never schedule upcoming in the past)
        LocalDate scheduleFrom = start.isBefore(LocalDate.now()) ? LocalDate.now() : start;
        LocalDate finalDate = assignDatesForRebalance(rawSessions, start, scheduleFrom, target, allowedDays, dailyMinutes);
        if (finalDate.isAfter(target)) {
            plan.setTargetDate(finalDate);
            plan.setAdaptationNote("Extended target date to " + finalDate
                    + " to keep every day within your " + dailyMinutes + "m daily study limit.");
        }

        plan.getSessions().addAll(rawSessions);
        rebuildMilestones(plan);

        StudyPlan saved = studyPlanRepository.save(plan);
        recommendationService.invalidateUserCache(user.getId());
        return saved;
    }

    @Transactional
    public StudyPlan rebalancePlan(String email, Long planId, StudyPlanRebalanceRequest request) {
        User user = getUserByEmail(email);
        syncMissedSessions(user.getId());
        StudyPlan plan = getOwnedPlan(user.getId(), planId);

        int newDaily = request.getDailyMinutes() != null
                ? Math.max(15, Math.min(480, request.getDailyMinutes()))
                : plan.getDailyMinutes();
        if (request.isLighterPace()) {
            newDaily = Math.max(15, (int) Math.round(newDaily * 0.75));
        }

        String newDaysStr = request.getPreferredDays() != null && !request.getPreferredDays().isBlank()
                ? normalizePreferredDays(request.getPreferredDays())
                : plan.getPreferredDays();
        Set<DayOfWeek> allowedDays = parseDaySet(newDaysStr);

        LocalDate today = LocalDate.now();
        LocalDate requestedTarget = request.getTargetDate() != null
                ? request.getTargetDate()
                : (plan.getTargetDate().isBefore(today) ? today.plusDays(14) : plan.getTargetDate());
        if (requestedTarget.isBefore(today)) {
            throw new ApiException(400, "Target completion date cannot be in the past when rebalancing");
        }

        List<StudySession> completedOrSkipped = plan.getSessions().stream()
                .filter(s -> "COMPLETED".equals(s.getStatus()) || "SKIPPED".equals(s.getStatus()))
                .toList();

        List<StudySession> pending = plan.getSessions().stream()
                .filter(s -> !"COMPLETED".equals(s.getStatus()) && !"SKIPPED".equals(s.getStatus()))
                .toList();

        // Split any pending session exceeding newDaily so daily time cap is strictly honored
        List<StudySession> rechunked = new ArrayList<>();
        int nextOrder = completedOrSkipped.size() + 1;
        for (StudySession s : pending) {
            int rem = s.getEstimatedMinutes();
            if (rem <= newDaily) {
                s.setStatus("UPCOMING");
                s.setSessionOrder(nextOrder++);
                rechunked.add(s);
            } else {
                int parts = (int) Math.ceil((double) rem / newDaily);
                for (int i = 0; i < parts; i++) {
                    int mins = Math.min(newDaily, rem - i * newDaily);
                    StudySession chunk = new StudySession();
                    chunk.setStudyPlan(plan);
                    chunk.setUserId(user.getId());
                    chunk.setSessionOrder(nextOrder++);
                    chunk.setTitle(s.getTitle() + " (Part " + (i + 1) + "/" + parts + ")");
                    chunk.setFocusTopic(s.getFocusTopic());
                    chunk.setSessionType(s.getSessionType());
                    chunk.setVideoId(s.getVideoId());
                    chunk.setCourseTitle(s.getCourseTitle());
                    chunk.setChannelTitle(s.getChannelTitle());
                    chunk.setThumbnailUrl(s.getThumbnailUrl());
                    chunk.setPartLabel("Part " + (i + 1) + " of " + parts);
                    chunk.setEstimatedMinutes(mins);
                    chunk.setDurationEstimated(s.isDurationEstimated());
                    chunk.setStatus("UPCOMING");
                    rechunked.add(chunk);
                }
            }
        }

        LocalDate finalDate = assignDatesForRebalance(rechunked, plan.getStartDate(), today, requestedTarget, allowedDays, newDaily);

        plan.getSessions().clear();
        plan.getSessions().addAll(completedOrSkipped);
        plan.getSessions().addAll(rechunked);

        plan.setDailyMinutes(newDaily);
        plan.setPreferredDays(newDaysStr);
        plan.setTargetDate(finalDate.isAfter(requestedTarget) ? finalDate : requestedTarget);
        plan.setUpdatedAt(LocalDateTime.now());
        plan.setAdaptationNote((request.isLighterPace() ? "Lighter pace applied (" : "Schedule rebalanced (")
                + newDaily + "m/day across " + newDaysStr + "); "
                + rechunked.size() + " upcoming session(s) scheduled through " + plan.getTargetDate() + ".");

        rebuildMilestones(plan);
        StudyPlan saved = studyPlanRepository.save(plan);
        recommendationService.invalidateUserCache(user.getId());
        return saved;
    }

    @Transactional
    public StudyPlan completeSession(String email, Long planId, Long sessionId, Integer actualMinutes) {
        User user = getUserByEmail(email);
        StudyPlan plan = getOwnedPlan(user.getId(), planId);
        StudySession session = findOwnedSession(plan, sessionId);

        session.setStatus("COMPLETED");
        session.setCompletedAt(LocalDateTime.now());
        session.setActualMinutes(actualMinutes != null ? actualMinutes : session.getEstimatedMinutes());

        // Check if all sessions in the plan for this video are completed -> update WatchHistory
        if (session.getVideoId() != null && !session.getVideoId().isBlank()) {
            boolean allCourseSessionsDone = plan.getSessions().stream()
                    .filter(s -> session.getVideoId().equals(s.getVideoId()) && "COURSE_STUDY".equals(s.getSessionType()))
                    .allMatch(s -> "COMPLETED".equals(s.getStatus()));
            if (allCourseSessionsDone) {
                watchHistoryRepository.findFirstByUserIdAndVideoIdOrderByWatchedAtDesc(user.getId(), session.getVideoId())
                        .ifPresent(wh -> {
                            wh.setCompleted(true);
                            watchHistoryRepository.save(wh);
                        });
            }
        }

        // Update milestones & plan status
        updateMilestoneCompletion(plan);
        boolean allPlanDone = plan.getSessions().stream()
                .allMatch(s -> "COMPLETED".equals(s.getStatus()) || "SKIPPED".equals(s.getStatus()));
        if (allPlanDone) {
            plan.setStatus("COMPLETED");
        }
        if (actualMinutes != null && actualMinutes > session.getEstimatedMinutes() * 1.4) {
            long overtimeCount = plan.getSessions().stream()
                    .filter(s -> "COMPLETED".equals(s.getStatus())
                            && s.getActualMinutes() != null
                            && s.getEstimatedMinutes() != null
                            && s.getActualMinutes() > s.getEstimatedMinutes() * 1.4)
                    .count();
            if (overtimeCount >= 2 && plan.getDailyMinutes() > 15 && !allPlanDone) {
                int adjustedDaily = Math.max(15, (int) Math.round(plan.getDailyMinutes() * 0.75));
                adaptRemainingPace(user.getId(), plan, adjustedDaily,
                        "Adapted future pace to " + adjustedDaily + "m/day after " + overtimeCount
                                + " completed sessions exceeded estimated durations.");
            } else {
                plan.setAdaptationNote("Recent session \"" + session.getTitle() + "\" took " + actualMinutes
                        + "m vs " + session.getEstimatedMinutes()
                        + "m estimated. Consider rebalancing to a lighter daily pace if needed.");
            }
        }
        plan.setUpdatedAt(LocalDateTime.now());

        StudyPlan saved = studyPlanRepository.save(plan);
        recommendationService.invalidateUserCache(user.getId());
        return saved;
    }

    @Transactional
    public StudyPlan rescheduleSession(String email, Long planId, Long sessionId, LocalDate newDate) {
        if (newDate == null) {
            throw new ApiException(400, "Scheduled date is required");
        }
        if (newDate.isBefore(LocalDate.now())) {
            throw new ApiException(400, "Cannot reschedule a session to a past date");
        }

        User user = getUserByEmail(email);
        StudyPlan plan = getOwnedPlan(user.getId(), planId);
        StudySession session = findOwnedSession(plan, sessionId);

        session.setScheduledDate(newDate);
        session.setStatus("UPCOMING");
        session.setWeekNumber(computeWeekNumber(plan.getStartDate(), newDate));

        // Ensure rescheduling onto newDate never causes newDate (or any following day) to exceed dailyMinutes
        int dailyCap = plan.getDailyMinutes();
        List<StudySession> sameDayUpcoming = plan.getSessions().stream()
                .filter(s -> "UPCOMING".equals(s.getStatus()) && newDate.equals(s.getScheduledDate()))
                .toList();
        int totalOnNewDate = sameDayUpcoming.stream().mapToInt(StudySession::getEstimatedMinutes).sum();
        String overflowNote = "";
        if (totalOnNewDate > dailyCap) {
            Set<DayOfWeek> allowedDays = parseDaySet(normalizePreferredDays(plan.getPreferredDays()));
            List<StudySession> toReflow = new ArrayList<>();
            for (StudySession s : plan.getSessions()) {
                if ("UPCOMING".equals(s.getStatus()) && !s.getScheduledDate().isBefore(newDate)) {
                    if (s != session && !Objects.equals(s.getId(), session.getId())) {
                        toReflow.add(s);
                    }
                }
            }
            // Start overflowing other sessions after reserving the rescheduled session on newDate
            int usedOnNewDate = Math.min(dailyCap, session.getEstimatedMinutes());
            LocalDate overflowStart = usedOnNewDate >= dailyCap ? newDate.plusDays(1) : newDate;
            LocalDate cursor = overflowStart;
            int usedToday = overflowStart.equals(newDate) ? usedOnNewDate : 0;
            for (StudySession s : toReflow) {
                int mins = Math.min(dailyCap, Math.max(5, s.getEstimatedMinutes()));
                if (usedToday > 0 && usedToday + mins > dailyCap) {
                    cursor = nextAllowedDay(cursor.plusDays(1), allowedDays);
                    usedToday = 0;
                } else if (!cursor.equals(newDate) && !allowedDays.contains(cursor.getDayOfWeek())) {
                    cursor = nextAllowedDay(cursor, allowedDays);
                }
                s.setScheduledDate(cursor);
                s.setWeekNumber(computeWeekNumber(plan.getStartDate(), cursor));
                usedToday += mins;
                if (cursor.isAfter(plan.getTargetDate())) {
                    plan.setTargetDate(cursor);
                }
            }
            overflowNote = " Shifted later upcoming sessions to stay within " + dailyCap + "m/day.";
        }

        if (newDate.isAfter(plan.getTargetDate())) {
            plan.setTargetDate(newDate);
        }
        plan.setStatus("ACTIVE");
        plan.setAdaptationNote("Rescheduled \"" + session.getTitle() + "\" to " + newDate + "." + overflowNote);
        plan.setUpdatedAt(LocalDateTime.now());

        rebuildMilestones(plan);
        StudyPlan saved = studyPlanRepository.save(plan);
        recommendationService.invalidateUserCache(user.getId());
        return saved;
    }

    private void adaptRemainingPace(Long userId, StudyPlan plan, int newDaily, String note) {
        Set<DayOfWeek> allowedDays = parseDaySet(normalizePreferredDays(plan.getPreferredDays()));
        List<StudySession> preserved = plan.getSessions().stream()
                .filter(s -> !"UPCOMING".equals(s.getStatus()))
                .toList();
        List<StudySession> upcoming = plan.getSessions().stream()
                .filter(s -> "UPCOMING".equals(s.getStatus()))
                .toList();

        List<StudySession> rechunked = new ArrayList<>();
        int nextOrder = preserved.size() + 1;
        for (StudySession s : upcoming) {
            int rem = s.getEstimatedMinutes();
            if (rem <= newDaily) {
                s.setSessionOrder(nextOrder++);
                rechunked.add(s);
            } else {
                int parts = (int) Math.ceil((double) rem / newDaily);
                for (int i = 0; i < parts; i++) {
                    int mins = Math.min(newDaily, rem - i * newDaily);
                    StudySession chunk = new StudySession();
                    chunk.setStudyPlan(plan);
                    chunk.setUserId(userId);
                    chunk.setSessionOrder(nextOrder++);
                    chunk.setTitle(s.getTitle() + " (Part " + (i + 1) + "/" + parts + ")");
                    chunk.setFocusTopic(s.getFocusTopic());
                    chunk.setSessionType(s.getSessionType());
                    chunk.setVideoId(s.getVideoId());
                    chunk.setCourseTitle(s.getCourseTitle());
                    chunk.setChannelTitle(s.getChannelTitle());
                    chunk.setThumbnailUrl(s.getThumbnailUrl());
                    chunk.setPartLabel("Part " + (i + 1) + " of " + parts);
                    chunk.setEstimatedMinutes(mins);
                    chunk.setDurationEstimated(s.isDurationEstimated());
                    chunk.setStatus("UPCOMING");
                    rechunked.add(chunk);
                }
            }
        }

        LocalDate today = LocalDate.now();
        LocalDate baseTarget = plan.getTargetDate().isBefore(today) ? today.plusDays(14) : plan.getTargetDate();
        LocalDate finalDate = assignDatesForRebalance(rechunked, plan.getStartDate(), today.plusDays(1), baseTarget, allowedDays, newDaily);

        plan.getSessions().clear();
        plan.getSessions().addAll(preserved);
        plan.getSessions().addAll(rechunked);
        plan.setDailyMinutes(newDaily);
        if (finalDate.isAfter(plan.getTargetDate())) {
            plan.setTargetDate(finalDate);
        }
        plan.setAdaptationNote(note);
        rebuildMilestones(plan);
    }

    @Transactional
    public StudyPlan skipSession(String email, Long planId, Long sessionId) {
        User user = getUserByEmail(email);
        StudyPlan plan = getOwnedPlan(user.getId(), planId);
        StudySession session = findOwnedSession(plan, sessionId);

        session.setStatus("SKIPPED");
        plan.setUpdatedAt(LocalDateTime.now());
        updateMilestoneCompletion(plan);

        StudyPlan saved = studyPlanRepository.save(plan);
        recommendationService.invalidateUserCache(user.getId());
        return saved;
    }

    @Transactional
    public void deletePlan(String email, Long planId) {
        User user = getUserByEmail(email);
        StudyPlan plan = getOwnedPlan(user.getId(), planId);
        studyPlanRepository.delete(plan);
        recommendationService.invalidateUserCache(user.getId());
    }

    private StudySession findOwnedSession(StudyPlan plan, Long sessionId) {
        return plan.getSessions().stream()
                .filter(s -> s.getId() != null && s.getId().equals(sessionId))
                .findFirst()
                .orElseThrow(() -> new ApiException(404, "Study session not found in this plan"));
    }

    private List<StudySession> buildCourseSessions(
            Long userId,
            StudyPlan plan,
            List<StudyCourseInputDto> courses,
            int dailyMinutes) {
        List<StudySession> list = new ArrayList<>();
        int order = 1;
        int studyCountSinceRevision = 0;

        for (StudyCourseInputDto course : courses) {
            boolean estimated = course.getDurationSeconds() == null || course.getDurationSeconds() <= 0;
            int totalMinutes = estimated ? 60 : Math.max(5, (int) Math.round(course.getDurationSeconds() / 60.0));

            int numParts = Math.max(1, (int) Math.ceil((double) totalMinutes / dailyMinutes));
            int remaining = totalMinutes;

            for (int i = 0; i < numParts; i++) {
                int partMinutes = Math.min(dailyMinutes, remaining);
                remaining -= partMinutes;

                StudySession session = new StudySession();
                session.setStudyPlan(plan);
                session.setUserId(userId);
                session.setSessionOrder(order++);
                String partLabel = numParts > 1 ? "Part " + (i + 1) + " of " + numParts : "Complete Session";
                session.setPartLabel(partLabel);
                session.setTitle(numParts > 1
                        ? course.getTitle() + " (" + partLabel + ")"
                        : course.getTitle());
                session.setFocusTopic(estimated
                        ? "Study session (duration estimated at 60m — YouTube metadata unavailable)"
                        : "Focused study block for " + plan.getLearningGoal());
                session.setSessionType("COURSE_STUDY");
                session.setVideoId(course.getVideoId());
                session.setCourseTitle(course.getTitle());
                session.setChannelTitle(course.getChannelTitle());
                session.setThumbnailUrl(course.getThumbnailUrl());
                session.setEstimatedMinutes(partMinutes);
                session.setDurationEstimated(estimated);
                session.setStatus("UPCOMING");
                list.add(session);

                studyCountSinceRevision++;
                if (studyCountSinceRevision >= 3) {
                    StudySession rev = new StudySession();
                    rev.setStudyPlan(plan);
                    rev.setUserId(userId);
                    rev.setSessionOrder(order++);
                    rev.setTitle("Practice & Active Recall: " + course.getTitle());
                    rev.setFocusTopic("Review timestamps, solve practice problems, and verify key takeaways.");
                    rev.setSessionType("REVISION");
                    rev.setVideoId(course.getVideoId());
                    rev.setCourseTitle(course.getTitle());
                    rev.setChannelTitle(course.getChannelTitle());
                    rev.setThumbnailUrl(course.getThumbnailUrl());
                    rev.setPartLabel("Revision");
                    rev.setEstimatedMinutes(Math.min(dailyMinutes, Math.max(15, dailyMinutes / 2)));
                    rev.setDurationEstimated(false);
                    rev.setStatus("UPCOMING");
                    list.add(rev);
                    studyCountSinceRevision = 0;
                }
            }
        }

        // Add final synthesis revision if last session wasn't already revision and we have >= 2 sessions
        if (list.size() >= 2 && !"REVISION".equals(list.get(list.size() - 1).getSessionType())) {
            StudyCourseInputDto lastCourse = courses.get(courses.size() - 1);
            StudySession finalRev = new StudySession();
            finalRev.setStudyPlan(plan);
            finalRev.setUserId(userId);
            finalRev.setSessionOrder(order);
            finalRev.setTitle("Final Review & Assessment: " + plan.getLearningGoal());
            finalRev.setFocusTopic("Consolidate notes across courses and self-test core concepts.");
            finalRev.setSessionType("REVISION");
            finalRev.setVideoId(lastCourse.getVideoId());
            finalRev.setCourseTitle(lastCourse.getTitle());
            finalRev.setChannelTitle(lastCourse.getChannelTitle());
            finalRev.setThumbnailUrl(lastCourse.getThumbnailUrl());
            finalRev.setPartLabel("Capstone Review");
            finalRev.setEstimatedMinutes(Math.min(dailyMinutes, Math.max(20, dailyMinutes / 2)));
            finalRev.setDurationEstimated(false);
            finalRev.setStatus("UPCOMING");
            list.add(finalRev);
        }

        return list;
    }

    private LocalDate assignDatesForRebalance(
            List<StudySession> sessions,
            LocalDate planStart,
            LocalDate scheduleFrom,
            LocalDate targetDate,
            Set<DayOfWeek> allowedDays,
            int dailyMinutes) {
        if (sessions.isEmpty()) return targetDate;

        LocalDate cursor = scheduleFrom;
        while (!allowedDays.contains(cursor.getDayOfWeek())) {
            cursor = cursor.plusDays(1);
        }

        int usedToday = 0;
        LocalDate lastAssigned = cursor;

        for (StudySession session : sessions) {
            int mins = Math.min(dailyMinutes, Math.max(5, session.getEstimatedMinutes()));
            session.setEstimatedMinutes(mins);

            if (usedToday > 0 && usedToday + mins > dailyMinutes) {
                cursor = nextAllowedDay(cursor.plusDays(1), allowedDays);
                usedToday = 0;
            }

            session.setScheduledDate(cursor);
            session.setWeekNumber(computeWeekNumber(planStart, cursor));
            usedToday += mins;
            lastAssigned = cursor;
        }

        return lastAssigned;
    }

    private LocalDate nextAllowedDay(LocalDate candidate, Set<DayOfWeek> allowedDays) {
        LocalDate d = candidate;
        for (int i = 0; i < 14; i++) {
            if (allowedDays.contains(d.getDayOfWeek())) return d;
            d = d.plusDays(1);
        }
        return candidate;
    }

    private int computeWeekNumber(LocalDate start, LocalDate date) {
        long days = ChronoUnit.DAYS.between(start, date);
        return (int) Math.max(1, (days / 7) + 1);
    }

    private void rebuildMilestones(StudyPlan plan) {
        Map<Integer, LocalDateTime> priorCompletedAt = new HashMap<>();
        for (LearningMilestone existing : plan.getMilestones()) {
            if (existing.isCompleted() && existing.getCompletedAt() != null) {
                priorCompletedAt.put(existing.getWeekNumber(), existing.getCompletedAt());
            }
        }
        plan.getMilestones().clear();
        Map<Integer, List<StudySession>> byWeek = plan.getSessions().stream()
                .collect(Collectors.groupingBy(StudySession::getWeekNumber, TreeMap::new, Collectors.toList()));

        int order = 1;
        for (Map.Entry<Integer, List<StudySession>> entry : byWeek.entrySet()) {
            int week = entry.getKey();
            List<StudySession> weekSessions = entry.getValue();
            LocalDate weekEnd = weekSessions.stream()
                    .map(StudySession::getScheduledDate)
                    .max(LocalDate::compareTo)
                    .orElse(plan.getTargetDate());
            List<String> courses = weekSessions.stream()
                    .map(StudySession::getCourseTitle)
                    .filter(Objects::nonNull)
                    .distinct()
                    .limit(2)
                    .toList();

            LearningMilestone m = new LearningMilestone();
            m.setStudyPlan(plan);
            m.setUserId(plan.getUserId());
            m.setMilestoneOrder(order++);
            m.setWeekNumber(week);
            m.setTitle("Week " + week + " Milestone");
            m.setDescription(courses.isEmpty()
                    ? "Complete Week " + week + " scheduled study blocks"
                    : "Complete " + weekSessions.size() + " session(s): " + String.join(", ", courses));
            m.setTargetDate(weekEnd);
            boolean weekDone = weekSessions.stream()
                    .allMatch(s -> "COMPLETED".equals(s.getStatus()) || "SKIPPED".equals(s.getStatus()));
            m.setCompleted(weekDone);
            if (weekDone) {
                m.setCompletedAt(priorCompletedAt.getOrDefault(week, LocalDateTime.now()));
            }
            plan.getMilestones().add(m);
        }
    }

    private void updateMilestoneCompletion(StudyPlan plan) {
        Map<Integer, List<StudySession>> byWeek = plan.getSessions().stream()
                .collect(Collectors.groupingBy(StudySession::getWeekNumber));
        for (LearningMilestone m : plan.getMilestones()) {
            List<StudySession> weekSessions = byWeek.getOrDefault(m.getWeekNumber(), Collections.emptyList());
            boolean done = !weekSessions.isEmpty() && weekSessions.stream()
                    .allMatch(s -> "COMPLETED".equals(s.getStatus()) || "SKIPPED".equals(s.getStatus()));
            m.setCompleted(done);
            m.setCompletedAt(done ? (m.getCompletedAt() != null ? m.getCompletedAt() : LocalDateTime.now()) : null);
        }
    }

    private int computeStreakDays(List<StudySession> sessions) {
        Set<LocalDate> activeDates = sessions.stream()
                .filter(s -> "COMPLETED".equals(s.getStatus()) && s.getCompletedAt() != null)
                .map(s -> s.getCompletedAt().toLocalDate())
                .collect(Collectors.toSet());
        if (activeDates.isEmpty()) return 0;

        int streak = 0;
        LocalDate day = activeDates.contains(LocalDate.now()) ? LocalDate.now() : LocalDate.now().minusDays(1);
        while (activeDates.contains(day)) {
            streak++;
            day = day.minusDays(1);
        }
        return streak;
    }

    private List<String> buildAdaptationInsights(
            int completed,
            int missed,
            int skipped,
            int overtimeCount,
            int completedEst,
            int actualTotal) {
        List<String> insights = new ArrayList<>();
        if (missed >= 2) {
            insights.add("You have " + missed + " missed session(s). Consider rebalancing your plan to a lighter daily pace or rescheduling overdue sessions.");
        } else if (missed == 1) {
            insights.add("1 session was missed. Reschedule it to an upcoming study day so your weekly milestone stays on track.");
        }
        if (overtimeCount > 0) {
            insights.add(overtimeCount + " completed session(s) took longer than estimated (" + actualTotal + "m actual vs " + completedEst + "m estimated). Future sessions can be split shorter via Rebalance.");
        }
        if (completed > 0 && missed == 0 && overtimeCount == 0) {
            insights.add("Steady pace: " + completed + " session(s) completed on schedule.");
        }
        if (skipped >= 2) {
            insights.add(skipped + " session(s) were skipped; check Recommendations for foundational or shorter alternatives.");
        }
        return insights;
    }

    private String normalizePreferredDays(String days) {
        if (days == null || days.isBlank()) return "MON,TUE,WED,THU,FRI";
        List<String> valid = Arrays.stream(days.split(","))
                .map(s -> s.trim().toUpperCase(Locale.ROOT))
                .filter(s -> List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN").contains(s))
                .distinct()
                .toList();
        return valid.isEmpty() ? "MON,TUE,WED,THU,FRI" : String.join(",", valid);
    }

    private Set<DayOfWeek> parseDaySet(String normalizedDays) {
        Set<DayOfWeek> set = EnumSet.noneOf(DayOfWeek.class);
        for (String token : normalizedDays.split(",")) {
            switch (token) {
                case "MON" -> set.add(DayOfWeek.MONDAY);
                case "TUE" -> set.add(DayOfWeek.TUESDAY);
                case "WED" -> set.add(DayOfWeek.WEDNESDAY);
                case "THU" -> set.add(DayOfWeek.THURSDAY);
                case "FRI" -> set.add(DayOfWeek.FRIDAY);
                case "SAT" -> set.add(DayOfWeek.SATURDAY);
                case "SUN" -> set.add(DayOfWeek.SUNDAY);
                default -> {}
            }
        }
        if (set.isEmpty()) {
            set.addAll(EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY));
        }
        return set;
    }
}
