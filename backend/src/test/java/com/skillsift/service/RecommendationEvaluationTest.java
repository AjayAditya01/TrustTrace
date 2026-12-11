package com.skillsift.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillsift.client.GroqClient;
import com.skillsift.dto.RecommendationCategoryDto;
import com.skillsift.dto.RecommendationsResponseDto;
import com.skillsift.dto.RecommendedCourseDto;
import com.skillsift.model.*;
import com.skillsift.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationEvaluationTest {

    @Mock private UserRepository userRepository;
    @Mock private ProfileService profileService;
    @Mock private WatchHistoryRepository watchHistoryRepository;
    @Mock private PlaylistRepository playlistRepository;
    @Mock private PlaylistItemRepository playlistItemRepository;
    @Mock private StudySessionRepository studySessionRepository;
    @Mock private SearchCacheRepository searchCacheRepository;
    @Mock private GroqClient groqClient;

    private RecommendationService recommendationService;
    private final VerifiedCatalogProvider catalogProvider = new VerifiedCatalogProvider();

    @BeforeEach
    void setUp() {
        recommendationService = new RecommendationService(
                userRepository, profileService, watchHistoryRepository,
                playlistRepository, playlistItemRepository, studySessionRepository,
                searchCacheRepository, catalogProvider, groqClient, new ObjectMapper()
        );
        when(playlistRepository.findByUserIdOrderByCreatedAtDesc(org.mockito.ArgumentMatchers.anyLong()))
                .thenReturn(Collections.emptyList());
        when(searchCacheRepository.findAll()).thenReturn(Collections.emptyList());
        when(groqClient.generatePersonalizedRecommendations(anyMap(), anyList()))
                .thenReturn(new GroqClient.RecommendationAiResult(Collections.emptyMap(), false, "Rule-based evaluation mode"));
    }

    private LearningPreferences prefs(long userId, String interests, String skills, String level,
                                      String goal, String prefDur, int dailyMins) {
        LearningPreferences p = new LearningPreferences(userId);
        p.setInterests(interests);
        p.setSkills(skills);
        p.setSkillLevel(level);
        p.setLearningGoal(goal);
        p.setPreferredDuration(prefDur);
        p.setDailyStudyMinutes(dailyMins);
        p.setPreferredStudyDays("MON,TUE,WED,THU,FRI");
        p.setUpdatedAt(LocalDateTime.now());
        return p;
    }

    private void stubProfile(long id, String email, LearningPreferences p,
                             List<WatchHistory> history, List<StudySession> sessions) {
        User u = new User("Learner " + id, "B.Tech", "NIT", email, "hash");
        u.setId(id);
        when(userRepository.findByEmail(email)).thenReturn(Optional.of(u));
        when(profileService.getOrInitPreferences(id)).thenReturn(p);
        when(watchHistoryRepository.findByUserIdOrderByWatchedAtDesc(id)).thenReturn(history);
        when(studySessionRepository.findByUserIdOrderByScheduledDateAscSessionOrderAsc(id)).thenReturn(sessions);
    }

    /**
     * Phase 2.2 Evaluation Rubric (0-100):
     * Goal 25% + Level 20% + Interest 15% + Progression 15% + Duration 10% + Prerequisite 10% + Diversity 5%
     */
    private double scoreEvaluation(String name, RecommendationsResponseDto res, LearningPreferences prefs,
                                   Set<String> expectedTopics, Set<String> completedIds) {
        List<RecommendedCourseDto> all = res.getCategories().stream()
                .flatMap(c -> c.getCourses().stream())
                .toList();
        assertFalse(all.isEmpty(), name + " produced no recommendations");

        Set<String> seen = new HashSet<>();
        for (RecommendedCourseDto c : all) {
            assertTrue(seen.add(c.getVideoId()), name + " repeated videoId " + c.getVideoId());
            assertFalse(completedIds.contains(c.getVideoId()), name + " leaked completed videoId " + c.getVideoId());
            assertNotNull(c.getWhyRecommended());
            assertTrue(c.getWhyRecommended().length() >= 30, name + " generic short why: " + c.getWhyRecommended());
        }

        List<RecommendedCourseDto> topPrimary = res.getCategories().stream()
                .filter(c -> List.of("next_best_course", "recommended_for_you", "quick_sessions", "improve_weak_areas").contains(c.getId()))
                .flatMap(c -> c.getCourses().stream())
                .limit(4)
                .toList();
        if (topPrimary.isEmpty()) topPrimary = all.stream().limit(4).toList();

        int matchedGoal = 0, matchedLevel = 0, matchedInterest = 0;
        for (RecommendedCourseDto c : topPrimary) {
            String hay = (c.getTitle() + " " + c.getCategory() + " " + c.getWhyRecommended()).toLowerCase(Locale.ROOT);
            if (expectedTopics.stream().anyMatch(hay::contains)) matchedGoal++;
            if (expectedTopics.stream().anyMatch(hay::contains)) matchedInterest++;
            String cl = c.getLevel() != null ? c.getLevel().toLowerCase(Locale.ROOT) : "all";
            String tl = prefs.getSkillLevel().toLowerCase(Locale.ROOT);
            if (cl.equals(tl) || ("intermediate".equals(tl) && !"beginner".equals(cl))
                    || ("advanced".equals(tl) && "intermediate".equals(cl))
                    || ("beginner".equals(tl) && "intermediate".equals(cl))) {
                matchedLevel++;
            }
        }

        double goalScore = 25.0 * matchedGoal / topPrimary.size();
        double levelScore = 20.0 * matchedLevel / topPrimary.size();
        double interestScore = 15.0 * matchedInterest / topPrimary.size();
        double progressionScore = completedIds.isEmpty() || res.getCategories().stream().anyMatch(c -> "next_best_course".equals(c.getId())) ? 15.0 : 5.0;
        boolean durOk = !"short".equals(prefs.getPreferredDuration())
                || res.getCategories().stream().anyMatch(c -> "quick_sessions".equals(c.getId()));
        double durationScore = durOk ? 10.0 : 5.0;
        double prereqScore = topPrimary.stream().allMatch(c -> c.getPrerequisites() != null && !c.getPrerequisites().isBlank()) ? 10.0 : 5.0;
        long distinctCats = all.stream().map(RecommendedCourseDto::getCategory).filter(Objects::nonNull).distinct().count();
        double diversityScore = distinctCats >= 2 ? 5.0 : 2.5;

        double total = goalScore + levelScore + interestScore + progressionScore + durationScore + prereqScore + diversityScore;
        System.out.printf("EVAL [%s]: total=%.1f (goal=%.1f, level=%.1f, int=%.1f, prog=%.1f, dur=%.1f, prereq=%.1f, div=%.1f, cats=%d)%n",
                name, total, goalScore, levelScore, interestScore, progressionScore, durationScore, prereqScore, diversityScore, distinctCats);
        return total;
    }

    @Test
    void evaluateAllEightLearnerProfilesAndAdaptabilityScenarios() {
        long t0 = System.nanoTime();

        // Profile 1: Complete beginner learning Python (Scenario A baseline)
        LearningPreferences p1 = prefs(1L, "Python, Programming", "None", "Beginner",
                "Learn Python fundamentals", "medium", 60);
        stubProfile(1L, "p1@test.edu", p1, Collections.emptyList(), Collections.emptyList());
        RecommendationsResponseDto r1 = recommendationService.getRecommendations("p1@test.edu", true);
        double s1 = scoreEvaluation("1-Beginner-Python", r1, p1, Set.of("python", "dsa", "machine learning"), Set.of());
        assertTrue(s1 >= 80.0);
        // Scenario A: Now complete Python intro -> moves to next stage (ML/DSA) & excludes Python intro
        WatchHistory pyDone = new WatchHistory(1L, "rfscVS0vtbw", "Python Full Course for Beginners", "t", "freeCodeCamp.org");
        pyDone.setCompleted(true);
        when(watchHistoryRepository.findByUserIdOrderByWatchedAtDesc(1L)).thenReturn(List.of(pyDone));
        RecommendationsResponseDto r1Next = recommendationService.getRecommendations("p1@test.edu", false);
        assertTrue(r1Next.getCategories().stream().anyMatch(c -> "next_best_course".equals(c.getId())));
        assertTrue(r1Next.getCategories().stream().flatMap(c -> c.getCourses().stream())
                .noneMatch(c -> "rfscVS0vtbw".equals(c.getVideoId())));

        // Profile 2: Intermediate student learning full-stack development
        LearningPreferences p2 = prefs(2L, "React, Node, Backend, Microservices", "JavaScript, HTML", "Intermediate",
                "Full Stack Web Development", "any", 60);
        stubProfile(2L, "p2@test.edu", p2, Collections.emptyList(), Collections.emptyList());
        RecommendationsResponseDto r2 = recommendationService.getRecommendations("p2@test.edu", true);
        double s2 = scoreEvaluation("2-Intermediate-FullStack", r2, p2, Set.of("web", "react", "spring", "docker"), Set.of());
        assertTrue(s2 >= 80.0);

        // Profile 3: Advanced student learning machine learning (should NOT top-rank Beginner Python over Neural/LLM!)
        LearningPreferences p3 = prefs(3L, "Machine Learning, Deep Learning, LLM", "Python, Linear Algebra", "Advanced",
                "Build LLM and Deep Learning systems", "any", 90);
        stubProfile(3L, "p3@test.edu", p3, Collections.emptyList(), Collections.emptyList());
        RecommendationsResponseDto r3 = recommendationService.getRecommendations("p3@test.edu", true);
        List<RecommendedCourseDto> r3ForYou = r3.getCategories().stream()
                .filter(c -> "recommended_for_you".equals(c.getId()))
                .flatMap(c -> c.getCourses().stream())
                .toList();
        assertFalse(r3ForYou.isEmpty());
        assertTrue(List.of("kCc8FmEb1nY", "aircAruvnKk").contains(r3ForYou.get(0).getVideoId()),
                "Top pick for advanced ML learner should be Advanced LLM or Neural Networks, got: " + r3ForYou.get(0).getTitle());
        double s3 = scoreEvaluation("3-Advanced-ML", r3, p3, Set.of("ai", "neural", "llm", "machine learning"), Set.of());
        assertTrue(s3 >= 80.0);

        // Profile 4: Completed introductory JavaScript course (tests external/YT JS completion progression!)
        LearningPreferences p4 = prefs(4L, "JavaScript, Frontend", "HTML, CSS", "Beginner",
                "Build interactive web apps", "any", 45);
        WatchHistory jsDone = new WatchHistory(4L, "ext_js_intro_1", "JavaScript Crash Course for Beginners", "t", "YouTube");
        jsDone.setCompleted(true);
        stubProfile(4L, "p4@test.edu", p4, List.of(jsDone), Collections.emptyList());
        RecommendationsResponseDto r4 = recommendationService.getRecommendations("p4@test.edu", true);
        assertTrue(r4.getCategories().stream().anyMatch(c -> "next_best_course".equals(c.getId())
                        && c.getCourses().stream().anyMatch(course -> "SqcY0GlETPk".equals(course.getVideoId()))),
                "Should suggest Full Stack React & Node.js after completing JS intro");
        double s4 = scoreEvaluation("4-Completed-JS", r4, p4, Set.of("react", "web", "javascript"), Set.of("ext_js_intro_1"));
        assertTrue(s4 >= 80.0);

        // Profile 5: Repeatedly misses study sessions
        LearningPreferences p5 = prefs(5L, "Cloud, Docker", "Linux", "Intermediate",
                "Cloud Engineering", "medium", 45);
        StudySession miss1 = new StudySession();
        miss1.setVideoId("3c-iBn73dDE"); miss1.setCourseTitle("Docker & Kubernetes Full Course");
        miss1.setTitle("Docker Module 1"); miss1.setEstimatedMinutes(45);
        miss1.setScheduledDate(LocalDate.now().minusDays(2)); miss1.setStatus("MISSED");
        StudySession miss2 = new StudySession();
        miss2.setVideoId("3c-iBn73dDE"); miss2.setCourseTitle("Docker & Kubernetes Full Course");
        miss2.setTitle("Kubernetes Module 2"); miss2.setEstimatedMinutes(45);
        miss2.setScheduledDate(LocalDate.now().minusDays(1)); miss2.setStatus("MISSED");
        stubProfile(5L, "p5@test.edu", p5, Collections.emptyList(), List.of(miss1, miss2));
        RecommendationsResponseDto r5 = recommendationService.getRecommendations("p5@test.edu", true);
        assertTrue(r5.getCategories().stream().anyMatch(c -> "improve_weak_areas".equals(c.getId())
                && c.getCourses().stream().anyMatch(course -> "kUMe1FH4CHE".equals(course.getVideoId()))));
        scoreEvaluation("5-Repeated-Misses", r5, p5, Set.of("cloud", "aws", "docker"), Set.of());

        // Profile 6: Prefers short 20m sessions (Scenario D)
        LearningPreferences p6 = prefs(6L, "Web, JavaScript", "HTML", "Beginner",
                "Learn web basics", "short", 20);
        stubProfile(6L, "p6@test.edu", p6, Collections.emptyList(), Collections.emptyList());
        RecommendationsResponseDto r6 = recommendationService.getRecommendations("p6@test.edu", true);
        Optional<RecommendationCategoryDto> quickCat = r6.getCategories().stream()
                .filter(c -> "quick_sessions".equals(c.getId())).findFirst();
        assertTrue(quickCat.isPresent(), "Quick sessions category should appear for 20m learner");
        // Verify honest explanation does NOT falsely say a 40m course fits in a single 20m block
        for (RecommendedCourseDto qc : quickCat.get().getCourses()) {
            if (qc.getEstimatedMinutes() > 20) {
                assertFalse(qc.getWhyRecommended().contains("Fits within a single 20m study block"),
                        "Must not falsely claim >20m course fits in 1x20m block");
            }
        }
        scoreEvaluation("6-Short-20m", r6, p6, Set.of("web", "javascript"), Set.of());

        // Profile 7: Limited 15m/day study time
        LearningPreferences p7 = prefs(7L, "Java, DSA", "Loops", "Beginner",
                "Placements & Interviews", "any", 15);
        stubProfile(7L, "p7@test.edu", p7, Collections.emptyList(), Collections.emptyList());
        RecommendationsResponseDto r7 = recommendationService.getRecommendations("p7@test.edu", true);
        assertTrue(r7.getCategories().stream().flatMap(c -> c.getCourses().stream())
                .allMatch(c -> c.getWhyRecommended().contains("15m/day")));
        scoreEvaluation("7-Tight-15m", r7, p7, Set.of("java", "dsa", "placements"), Set.of());

        // Profile 8 & Scenario C: Learner changes goal from Web Development to Machine Learning -> cache auto-invalidates
        LearningPreferences p8 = prefs(8L, "React, Frontend", "JavaScript", "Beginner",
                "Full Stack Web Development", "any", 60);
        stubProfile(8L, "p8@test.edu", p8, Collections.emptyList(), Collections.emptyList());
        RecommendationsResponseDto beforeGoalChange = recommendationService.getRecommendations("p8@test.edu", false);
        assertTrue(beforeGoalChange.getCategories().stream()
                .filter(c -> "recommended_for_you".equals(c.getId()))
                .flatMap(c -> c.getCourses().stream())
                .anyMatch(c -> "web".equals(c.getCategory()) || "languages".equals(c.getCategory())));

        // Mutate goal & interests WITHOUT calling invalidateUserCache manually
        p8.setLearningGoal("Become a Machine Learning engineer");
        p8.setInterests("Machine Learning, Python, Neural Networks");
        p8.setUpdatedAt(LocalDateTime.now().plusSeconds(5));
        RecommendationsResponseDto afterGoalChange = recommendationService.getRecommendations("p8@test.edu", false);
        List<RecommendedCourseDto> mlPicks = afterGoalChange.getCategories().stream()
                .filter(c -> "recommended_for_you".equals(c.getId()))
                .flatMap(c -> c.getCourses().stream())
                .toList();
        assertTrue(mlPicks.stream().anyMatch(c -> "ai".equals(c.getCategory())),
                "Changing goal to ML must immediately surface AI/ML courses");

        long elapsedMs = (System.nanoTime() - t0) / 1_000_000;
        System.out.println("Evaluated 8 profiles + Scenarios A/C/D in " + elapsedMs + " ms");
    }
}
