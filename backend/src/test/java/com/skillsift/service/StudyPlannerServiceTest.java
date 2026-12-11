package com.skillsift.service;

import com.skillsift.client.GroqClient;
import com.skillsift.dto.*;
import com.skillsift.exception.ApiException;
import com.skillsift.model.LearningMilestone;
import com.skillsift.model.StudyPlan;
import com.skillsift.model.StudySession;
import com.skillsift.model.User;
import com.skillsift.model.WatchHistory;
import com.skillsift.repository.StudyPlanRepository;
import com.skillsift.repository.StudySessionRepository;
import com.skillsift.repository.UserRepository;
import com.skillsift.repository.WatchHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudyPlannerServiceTest {

    @Mock
    private StudyPlanRepository studyPlanRepository;
    @Mock
    private StudySessionRepository studySessionRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private WatchHistoryRepository watchHistoryRepository;
    @Mock
    private RecommendationService recommendationService;
    @Mock
    private GroqClient groqClient;

    private StudyPlannerService studyPlannerService;
    private User user;

    @BeforeEach
    void setUp() {
        studyPlannerService = new StudyPlannerService(
                studyPlanRepository,
                studySessionRepository,
                userRepository,
                watchHistoryRepository,
                recommendationService,
                groqClient
        );
        user = new User("Rohan", "B.Tech", "DTU", "rohan@test.edu", "hash");
        user.setId(7L);
    }

    @Test
    void createPlanRespectsDailyMinuteCapAddsRevisionsAndLabelsEstimatedDurations() {
        when(userRepository.findByEmail("rohan@test.edu")).thenReturn(Optional.of(user));
        when(groqClient.generateStudySessionFocusLabels(anyString(), anyString(), anyList()))
                .thenReturn(new GroqClient.StudyLabelResult(Collections.emptyMap(), false));
        when(studyPlanRepository.save(any(StudyPlan.class))).thenAnswer(inv -> {
            StudyPlan p = inv.getArgument(0);
            p.setId(100L);
            long sid = 1L;
            for (StudySession s : p.getSessions()) {
                s.setId(sid++);
            }
            return p;
        });

        StudyCourseInputDto knownDuration = new StudyCourseInputDto();
        knownDuration.setVideoId("vid1");
        knownDuration.setTitle("React Complete Guide");
        knownDuration.setChannelTitle("Codevolution");
        knownDuration.setDurationSeconds(7200L); // 120 mins -> split into chunks <= 45m

        StudyCourseInputDto missingDuration = new StudyCourseInputDto();
        missingDuration.setVideoId("vid2");
        missingDuration.setTitle("React Testing Crash Course");
        missingDuration.setChannelTitle("Net Ninja");
        missingDuration.setDurationSeconds(null); // missing -> marked durationEstimated=true

        StudyPlanCreateRequest req = new StudyPlanCreateRequest();
        req.setLearningGoal("Master React");
        req.setSkillLevel("Beginner");
        req.setDailyMinutes(45);
        req.setPreferredDays("MON,TUE,WED,THU,FRI");
        req.setStartDate(LocalDate.now());
        req.setTargetDate(LocalDate.now().plusDays(1)); // Tight target -> plan auto-extends safely
        req.setCourses(List.of(knownDuration, missingDuration));

        StudyPlan plan = studyPlannerService.createPlan("rohan@test.edu", req);

        assertEquals(45, plan.getDailyMinutes());
        assertFalse(plan.getSessions().isEmpty());
        assertFalse(plan.getMilestones().isEmpty());

        // Verify no single session exceeds dailyMinutes and total per day never exceeds dailyMinutes
        Map<LocalDate, Integer> minutesPerDay = new HashMap<>();
        for (StudySession s : plan.getSessions()) {
            assertTrue(s.getEstimatedMinutes() <= 45, "Session exceeded daily cap: " + s.getEstimatedMinutes());
            minutesPerDay.merge(s.getScheduledDate(), s.getEstimatedMinutes(), Integer::sum);
        }
        minutesPerDay.forEach((d, mins) -> assertTrue(mins <= 45, "Day " + d + " exceeded daily budget: " + mins));

        // Verify revision session added & unknown duration flagged honestly
        assertTrue(plan.getSessions().stream().anyMatch(s -> "REVISION".equals(s.getSessionType())));
        assertTrue(plan.getSessions().stream().anyMatch(s -> "vid2".equals(s.getVideoId()) && s.isDurationEstimated()));
        assertTrue(plan.getSessions().stream().anyMatch(s -> "vid1".equals(s.getVideoId()) && !s.isDurationEstimated()));
        verify(recommendationService).invalidateUserCache(7L);
    }

    @Test
    void completeSessionUpdatesProgressMilestonesAndWatchHistoryAndFlagsOvertime() {
        when(userRepository.findByEmail("rohan@test.edu")).thenReturn(Optional.of(user));

        StudyPlan plan = new StudyPlan();
        plan.setId(50L);
        plan.setUserId(7L);
        plan.setTitle("Python Plan");
        plan.setLearningGoal("Learn Python");
        plan.setDailyMinutes(45);
        plan.setPreferredDays("MON,TUE,WED,THU,FRI");
        plan.setStartDate(LocalDate.now());
        plan.setTargetDate(LocalDate.now().plusDays(7));

        StudySession s1 = new StudySession();
        s1.setId(501L);
        s1.setStudyPlan(plan);
        s1.setUserId(7L);
        s1.setWeekNumber(1);
        s1.setSessionOrder(1);
        s1.setScheduledDate(LocalDate.now());
        s1.setTitle("Python Basics");
        s1.setSessionType("COURSE_STUDY");
        s1.setVideoId("rfscVS0vtbw");
        s1.setCourseTitle("Python Full Course");
        s1.setEstimatedMinutes(30);
        s1.setStatus("UPCOMING");

        LearningMilestone m1 = new LearningMilestone();
        m1.setStudyPlan(plan);
        m1.setUserId(7L);
        m1.setMilestoneOrder(1);
        m1.setWeekNumber(1);
        m1.setTitle("Week 1 Milestone");
        m1.setTargetDate(LocalDate.now().plusDays(6));

        plan.getSessions().add(s1);
        plan.getMilestones().add(m1);

        WatchHistory wh = new WatchHistory(7L, "rfscVS0vtbw", "Python Full Course", "thumb", "freeCodeCamp");
        when(studyPlanRepository.findById(50L)).thenReturn(Optional.of(plan));
        when(watchHistoryRepository.findFirstByUserIdAndVideoIdOrderByWatchedAtDesc(7L, "rfscVS0vtbw"))
                .thenReturn(Optional.of(wh));
        when(studyPlanRepository.save(any(StudyPlan.class))).thenAnswer(inv -> inv.getArgument(0));

        StudyPlan updated = studyPlannerService.completeSession("rohan@test.edu", 50L, 501L, 60);

        assertEquals("COMPLETED", s1.getStatus());
        assertEquals(60, s1.getActualMinutes());
        assertTrue(wh.isCompleted());
        assertTrue(m1.isCompleted());
        assertEquals("COMPLETED", updated.getStatus());
        assertTrue(updated.getAdaptationNote().contains("lighter daily pace"));
    }

    @Test
    void rescheduleRejectsPastDatesRebalanceSupportsLighterPaceAndOwnershipIsEnforced() {
        when(userRepository.findByEmail("rohan@test.edu")).thenReturn(Optional.of(user));

        StudyPlan plan = new StudyPlan();
        plan.setId(60L);
        plan.setUserId(7L);
        plan.setDailyMinutes(60);
        plan.setPreferredDays("MON,TUE,WED,THU,FRI");
        plan.setStartDate(LocalDate.now().minusDays(3));
        plan.setTargetDate(LocalDate.now().plusDays(10));

        StudySession missed = new StudySession();
        missed.setId(601L);
        missed.setStudyPlan(plan);
        missed.setUserId(7L);
        missed.setWeekNumber(1);
        missed.setSessionOrder(1);
        missed.setScheduledDate(LocalDate.now().minusDays(1));
        missed.setTitle("Graphs Part 1");
        missed.setCourseTitle("Algorithms");
        missed.setSessionType("COURSE_STUDY");
        missed.setEstimatedMinutes(60);
        missed.setStatus("MISSED");
        plan.getSessions().add(missed);

        when(studyPlanRepository.findById(60L)).thenReturn(Optional.of(plan));

        // Past reschedule rejected
        ApiException pastEx = assertThrows(ApiException.class, () ->
                studyPlannerService.rescheduleSession("rohan@test.edu", 60L, 601L, LocalDate.now().minusDays(1)));
        assertEquals(400, pastEx.getStatus());

        // Valid future reschedule moves session back to UPCOMING
        when(studyPlanRepository.save(any(StudyPlan.class))).thenAnswer(inv -> inv.getArgument(0));
        studyPlannerService.rescheduleSession("rohan@test.edu", 60L, 601L, LocalDate.now().plusDays(2));
        assertEquals("UPCOMING", missed.getStatus());

        // Lighter pace rebalance shrinks dailyMinutes to ~75% (45m) and splits 60m session into 45m + 15m
        StudyPlanRebalanceRequest rebalanceReq = new StudyPlanRebalanceRequest();
        rebalanceReq.setLighterPace(true);
        StudyPlan rebalanced = studyPlannerService.rebalancePlan("rohan@test.edu", 60L, rebalanceReq);
        assertEquals(45, rebalanced.getDailyMinutes());
        assertTrue(rebalanced.getSessions().size() >= 2);
        assertTrue(rebalanced.getSessions().stream().allMatch(s -> s.getEstimatedMinutes() <= 45));

        // Non-owner user gets 403
        User intruder = new User("Intruder", "B.Tech", "Other", "intruder@test.edu", "hash");
        intruder.setId(999L);
        when(userRepository.findByEmail("intruder@test.edu")).thenReturn(Optional.of(intruder));

        ApiException forbiddenEx = assertThrows(ApiException.class, () ->
                studyPlannerService.getPlan("intruder@test.edu", 60L));
        assertEquals(403, forbiddenEx.getStatus());
    }

    @Test
    void timelineSyncsMissedSessionsAndCalculatesStreakAndInsights() {
        when(userRepository.findByEmail("rohan@test.edu")).thenReturn(Optional.of(user));

        StudyPlan plan = new StudyPlan();
        plan.setId(70L);
        plan.setUserId(7L);
        plan.setTitle("Systems Plan");
        plan.setLearningGoal("Systems");
        plan.setStartDate(LocalDate.now().minusDays(2));
        plan.setTargetDate(LocalDate.now().plusDays(5));

        StudySession overdue = new StudySession();
        overdue.setId(701L);
        overdue.setStudyPlan(plan);
        overdue.setUserId(7L);
        overdue.setSessionOrder(1);
        overdue.setScheduledDate(LocalDate.now().minusDays(1));
        overdue.setTitle("Overdue Session");
        overdue.setEstimatedMinutes(30);
        overdue.setStatus("UPCOMING");

        StudySession doneToday = new StudySession();
        doneToday.setId(702L);
        doneToday.setStudyPlan(plan);
        doneToday.setUserId(7L);
        doneToday.setSessionOrder(2);
        doneToday.setScheduledDate(LocalDate.now());
        doneToday.setTitle("Today Session");
        doneToday.setEstimatedMinutes(30);
        doneToday.setActualMinutes(25);
        doneToday.setStatus("COMPLETED");
        doneToday.setCompletedAt(java.time.LocalDateTime.now());

        plan.getSessions().addAll(List.of(overdue, doneToday));

        when(studySessionRepository.findByUserIdAndStatusAndScheduledDateBefore(eq(7L), eq("UPCOMING"), any(LocalDate.class)))
                .thenAnswer(inv -> {
                    overdue.setStatus("MISSED");
                    return List.of(overdue);
                });
        when(studyPlanRepository.findByUserIdOrderByCreatedAtDesc(7L)).thenReturn(List.of(plan));

        StudyTimelineDto timeline = studyPlannerService.getTimeline("rohan@test.edu");
        assertEquals(1, timeline.getCompletedCount());
        assertEquals(1, timeline.getMissedCount());
        assertEquals(50, timeline.getCompletionPercent());
        assertEquals(1, timeline.getCurrentStreakDays());
        assertFalse(timeline.getAdaptationInsights().isEmpty());
    }

    @Test
    void enforcesDailyLimitsAndPreferredDaysAcross15_30_60_120MinBudgetsAndShortCourses() {
        when(userRepository.findByEmail("rohan@test.edu")).thenReturn(Optional.of(user));
        when(groqClient.generateStudySessionFocusLabels(anyString(), anyString(), anyList()))
                .thenReturn(new GroqClient.StudyLabelResult(Collections.emptyMap(), false));
        when(studyPlanRepository.save(any(StudyPlan.class))).thenAnswer(inv -> inv.getArgument(0));

        StudyCourseInputDto longCourse = new StudyCourseInputDto();
        longCourse.setVideoId("dsa1");
        longCourse.setTitle("Algorithms Full Course");
        longCourse.setChannelTitle("freeCodeCamp");
        longCourse.setDurationSeconds(10800L); // 180m

        StudyCourseInputDto shortCourse = new StudyCourseInputDto();
        shortCourse.setVideoId("tiny1");
        shortCourse.setTitle("Git 10-Min Quick Refresher");
        shortCourse.setChannelTitle("Dev");
        shortCourse.setDurationSeconds(600L); // 10m -> must stay 10m, not inflated to 15m

        for (int daily : List.of(15, 30, 60, 120)) {
            StudyPlanCreateRequest req = new StudyPlanCreateRequest();
            req.setLearningGoal("DSA & Git");
            req.setDailyMinutes(daily);
            req.setPreferredDays("SAT,SUN"); // Weekend-only constraint
            req.setStartDate(LocalDate.now().minusDays(3)); // Past start date within 7d window
            req.setTargetDate(LocalDate.now().plusDays(1));
            req.setCourses(List.of(longCourse, shortCourse));

            StudyPlan plan = studyPlannerService.createPlan("rohan@test.edu", req);

            Map<LocalDate, Integer> minsByDay = new HashMap<>();
            for (StudySession s : plan.getSessions()) {
                assertFalse(s.getScheduledDate().isBefore(LocalDate.now()), "Never schedule UPCOMING in past");
                assertTrue(Set.of(java.time.DayOfWeek.SATURDAY, java.time.DayOfWeek.SUNDAY)
                        .contains(s.getScheduledDate().getDayOfWeek()), "Scheduled on disallowed day: " + s.getScheduledDate());
                assertTrue(s.getEstimatedMinutes() <= daily, "Session exceeded daily cap " + daily);
                minsByDay.merge(s.getScheduledDate(), s.getEstimatedMinutes(), Integer::sum);
            }
            minsByDay.forEach((d, total) -> assertTrue(total <= daily,
                    "Day " + d + " total " + total + " exceeded budget " + daily));
            assertTrue(plan.getSessions().stream().anyMatch(s -> "tiny1".equals(s.getVideoId()) && s.getEstimatedMinutes() == 10));
        }
    }

    @Test
    void rescheduleOntoFullDayReflowsLaterSessionsToHonorDailyLimit() {
        when(userRepository.findByEmail("rohan@test.edu")).thenReturn(Optional.of(user));
        when(studyPlanRepository.save(any(StudyPlan.class))).thenAnswer(inv -> inv.getArgument(0));

        LocalDate today = LocalDate.now();
        StudyPlan plan = new StudyPlan();
        plan.setId(88L);
        plan.setUserId(7L);
        plan.setDailyMinutes(45);
        plan.setPreferredDays("MON,TUE,WED,THU,FRI,SAT,SUN");
        plan.setStartDate(today.minusDays(2));
        plan.setTargetDate(today.plusDays(7));

        StudySession missed = new StudySession();
        missed.setId(1L); missed.setStudyPlan(plan); missed.setUserId(7L);
        missed.setWeekNumber(1); missed.setSessionOrder(1);
        missed.setScheduledDate(today.minusDays(1));
        missed.setTitle("Missed Part 1"); missed.setEstimatedMinutes(30); missed.setStatus("MISSED");

        StudySession todayExisting = new StudySession();
        todayExisting.setId(2L); todayExisting.setStudyPlan(plan); todayExisting.setUserId(7L);
        todayExisting.setWeekNumber(1); todayExisting.setSessionOrder(2);
        todayExisting.setScheduledDate(today);
        todayExisting.setTitle("Today Part 2"); todayExisting.setEstimatedMinutes(30); todayExisting.setStatus("UPCOMING");

        plan.getSessions().addAll(List.of(missed, todayExisting));
        when(studyPlanRepository.findById(88L)).thenReturn(Optional.of(plan));

        // Rescheduling 30m onto today when today already has 30m must reflow todayExisting so today <= 45m
        StudyPlan updated = studyPlannerService.rescheduleSession("rohan@test.edu", 88L, 1L, today);
        Map<LocalDate, Integer> byDay = new HashMap<>();
        for (StudySession s : updated.getSessions()) {
            assertEquals("UPCOMING", s.getStatus());
            byDay.merge(s.getScheduledDate(), s.getEstimatedMinutes(), Integer::sum);
        }
        byDay.forEach((d, total) -> assertTrue(total <= 45, "Overloaded day " + d + ": " + total + "m"));
        assertTrue(updated.getAdaptationNote().contains("Shifted later upcoming sessions"));
    }

    @Test
    void repeatedOvertimeSessionsAutomaticallyAdaptFutureSessionPace() {
        when(userRepository.findByEmail("rohan@test.edu")).thenReturn(Optional.of(user));
        when(studyPlanRepository.save(any(StudyPlan.class))).thenAnswer(inv -> inv.getArgument(0));

        LocalDate today = LocalDate.now();
        StudyPlan plan = new StudyPlan();
        plan.setId(99L);
        plan.setUserId(7L);
        plan.setDailyMinutes(60);
        plan.setPreferredDays("MON,TUE,WED,THU,FRI,SAT,SUN");
        plan.setStartDate(today);
        plan.setTargetDate(today.plusDays(10));

        StudySession s1 = new StudySession();
        s1.setId(11L); s1.setStudyPlan(plan); s1.setUserId(7L);
        s1.setWeekNumber(1); s1.setSessionOrder(1); s1.setScheduledDate(today);
        s1.setTitle("Block 1"); s1.setSessionType("COURSE_STUDY"); s1.setEstimatedMinutes(40);
        s1.setActualMinutes(70); s1.setStatus("COMPLETED");

        StudySession s2 = new StudySession();
        s2.setId(12L); s2.setStudyPlan(plan); s2.setUserId(7L);
        s2.setWeekNumber(1); s2.setSessionOrder(2); s2.setScheduledDate(today.plusDays(1));
        s2.setTitle("Block 2"); s2.setSessionType("COURSE_STUDY"); s2.setEstimatedMinutes(40); s2.setStatus("UPCOMING");

        StudySession s3 = new StudySession();
        s3.setId(13L); s3.setStudyPlan(plan); s3.setUserId(7L);
        s3.setWeekNumber(1); s3.setSessionOrder(3); s3.setScheduledDate(today.plusDays(2));
        s3.setTitle("Block 3"); s3.setSessionType("COURSE_STUDY"); s3.setEstimatedMinutes(60); s3.setStatus("UPCOMING");

        plan.getSessions().addAll(List.of(s1, s2, s3));
        when(studyPlanRepository.findById(99L)).thenReturn(Optional.of(plan));

        // 2nd overtime completion (75m vs 40m est) triggers Scenario F adaptation -> 75% of 60m = 45m/day & rechunks 60m Block 3!
        StudyPlan updated = studyPlannerService.completeSession("rohan@test.edu", 99L, 12L, 75);
        assertEquals(45, updated.getDailyMinutes());
        assertTrue(updated.getAdaptationNote().contains("Adapted future pace to 45m/day"));
        assertTrue(updated.getSessions().stream()
                .filter(s -> "UPCOMING".equals(s.getStatus()))
                .allMatch(s -> s.getEstimatedMinutes() <= 45));
    }
}
