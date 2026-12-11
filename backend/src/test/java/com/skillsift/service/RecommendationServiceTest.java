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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private ProfileService profileService;
    @Mock
    private WatchHistoryRepository watchHistoryRepository;
    @Mock
    private PlaylistRepository playlistRepository;
    @Mock
    private PlaylistItemRepository playlistItemRepository;
    @Mock
    private StudySessionRepository studySessionRepository;
    @Mock
    private SearchCacheRepository searchCacheRepository;
    @Mock
    private GroqClient groqClient;

    private RecommendationService recommendationService;
    private User user;
    private LearningPreferences prefs;

    @BeforeEach
    void setUp() {
        recommendationService = new RecommendationService(
                userRepository,
                profileService,
                watchHistoryRepository,
                playlistRepository,
                playlistItemRepository,
                studySessionRepository,
                searchCacheRepository,
                new VerifiedCatalogProvider(),
                groqClient,
                new ObjectMapper()
        );
        user = new User("Priya", "B.Tech", "NIT", "priya@test.edu", "hash");
        user.setId(42L);

        prefs = new LearningPreferences();
        prefs.setUserId(42L);
        prefs.setInterests("Python, Backend Development");
        prefs.setSkills("Variables, Functions");
        prefs.setSkillLevel("Beginner");
        prefs.setLearningGoal("Become a backend engineer with Python and APIs");
        prefs.setPreferredDuration("medium");
        prefs.setDailyStudyMinutes(60);
        prefs.setPreferredStudyDays("MON,TUE,WED,THU,FRI");

        when(userRepository.findByEmail("priya@test.edu")).thenReturn(Optional.of(user));
        when(profileService.getOrInitPreferences(42L)).thenReturn(prefs);
        when(playlistRepository.findByUserIdOrderByCreatedAtDesc(42L)).thenReturn(Collections.emptyList());
        when(searchCacheRepository.findAll()).thenReturn(Collections.emptyList());
        when(groqClient.generatePersonalizedRecommendations(anyMap(), anyList()))
                .thenReturn(new GroqClient.RecommendationAiResult(Collections.emptyMap(), false, "Fallback rule-based mode"));
    }

    @Test
    void recommendsRelevantCoursesAndDeduplicatesAcrossCategoriesWithoutEmptyCategories() {
        when(watchHistoryRepository.findByUserIdOrderByWatchedAtDesc(42L)).thenReturn(Collections.emptyList());
        when(studySessionRepository.findByUserIdOrderByScheduledDateAscSessionOrderAsc(42L)).thenReturn(Collections.emptyList());

        RecommendationsResponseDto res = recommendationService.getRecommendations("priya@test.edu", true);

        assertFalse(res.isAiGenerated());
        assertNotNull(res.getFallbackReason());
        assertFalse(res.getCategories().isEmpty());

        // No empty categories should be returned
        for (RecommendationCategoryDto cat : res.getCategories()) {
            assertFalse(cat.getCourses().isEmpty(), "Category " + cat.getId() + " should not be empty");
        }
        // Without watch history/struggles, continue_learning and improve_weak_areas should be absent
        assertTrue(res.getCategories().stream().noneMatch(c -> "continue_learning".equals(c.getId())));
        assertTrue(res.getCategories().stream().noneMatch(c -> "improve_weak_areas".equals(c.getId())));

        // Videos must never repeat across categories
        Set<String> seenVideoIds = new HashSet<>();
        for (RecommendationCategoryDto cat : res.getCategories()) {
            for (RecommendedCourseDto course : cat.getCourses()) {
                assertTrue(seenVideoIds.add(course.getVideoId()), "Duplicate course " + course.getVideoId());
                assertNotNull(course.getWhyRecommended());
                assertFalse(course.getWhyRecommended().isBlank());
            }
        }
    }

    @Test
    void excludesCompletedCourseSuggestsNextBestAndAdaptsToMissedAndOvertimeSessions() {
        // Completed AWS Cloud Practitioner (kUMe1FH4CHE -> nextVideoIds includes 3c-iBn73dDE)
        WatchHistory completedAws = new WatchHistory(42L, "kUMe1FH4CHE", "AWS Cloud Practitioner", "thumb", "Stephane Maarek");
        completedAws.setCompleted(true);
        // Incomplete Python course
        WatchHistory incompletePython = new WatchHistory(42L, "rfscVS0vtbw", "Python Full Course", "thumb", "freeCodeCamp.org");
        incompletePython.setCompleted(false);

        when(watchHistoryRepository.findByUserIdOrderByWatchedAtDesc(42L))
                .thenReturn(List.of(incompletePython, completedAws));

        // Missed & overtime sessions trigger Improve Your Weak Areas
        StudySession missed = new StudySession();
        missed.setVideoId("3c-iBn73dDE");
        missed.setCourseTitle("Docker & Kubernetes Full Course");
        missed.setTitle("Docker Module 1");
        missed.setEstimatedMinutes(45);
        missed.setScheduledDate(LocalDate.now().minusDays(2));
        missed.setStatus("MISSED");

        StudySession overtime = new StudySession();
        overtime.setVideoId("kUMe1FH4CHE");
        overtime.setCourseTitle("AWS Cloud");
        overtime.setTitle("IAM Deep Dive");
        overtime.setEstimatedMinutes(30);
        overtime.setActualMinutes(60); // > 1.4x estimated
        overtime.setScheduledDate(LocalDate.now().minusDays(1));
        overtime.setStatus("COMPLETED");

        when(studySessionRepository.findByUserIdOrderByScheduledDateAscSessionOrderAsc(42L))
                .thenReturn(List.of(missed, overtime));

        RecommendationsResponseDto res = recommendationService.getRecommendations("priya@test.edu", true);

        // Completed course must be excluded from all categories
        List<String> allRecommendedIds = res.getCategories().stream()
                .flatMap(c -> c.getCourses().stream())
                .map(RecommendedCourseDto::getVideoId)
                .toList();
        assertFalse(allRecommendedIds.contains("kUMe1FH4CHE"), "Completed course should be excluded");

        // Continue learning should include incomplete Python course
        assertTrue(res.getCategories().stream().anyMatch(c -> "continue_learning".equals(c.getId())
                && c.getCourses().stream().anyMatch(course -> "rfscVS0vtbw".equals(course.getVideoId()))));

        // Next Best Course should include Docker/Kubernetes following AWS completion
        assertTrue(res.getCategories().stream().anyMatch(c -> "next_best_course".equals(c.getId())
                && c.getCourses().stream().anyMatch(course -> "3c-iBn73dDE".equals(course.getVideoId()))));

        // Improve Your Weak Areas should appear due to missed + overtime sessions
        assertTrue(res.getCategories().stream().anyMatch(c -> "improve_weak_areas".equals(c.getId())));
        assertTrue(res.getAdaptationSummary().contains("missed") || res.getAdaptationSummary().contains("completed"));
    }

    @Test
    void usesGroqAiInsightsWhenValidAndCachesPerUser() {
        when(watchHistoryRepository.findByUserIdOrderByWatchedAtDesc(42L)).thenReturn(Collections.emptyList());
        when(studySessionRepository.findByUserIdOrderByScheduledDateAscSessionOrderAsc(42L)).thenReturn(Collections.emptyList());
        when(groqClient.generatePersonalizedRecommendations(anyMap(), anyList()))
                .thenReturn(new GroqClient.RecommendationAiResult(
                        Map.of("rfscVS0vtbw", new GroqClient.RecommendationInsight(
                                "Personalized AI insight for Priya's backend Python goal.",
                                "Backend Python Foundations",
                                "None"
                        )),
                        true,
                        null
                ));

        RecommendationsResponseDto first = recommendationService.getRecommendations("priya@test.edu", false);
        assertTrue(first.isAiGenerated());
        Optional<RecommendedCourseDto> pythonRec = first.getCategories().stream()
                .flatMap(c -> c.getCourses().stream())
                .filter(c -> "rfscVS0vtbw".equals(c.getVideoId()))
                .findFirst();
        assertTrue(pythonRec.isPresent());
        assertEquals("Personalized AI insight for Priya's backend Python goal.", pythonRec.get().getWhyRecommended());

        // Second call without refresh hits cache
        RecommendationsResponseDto second = recommendationService.getRecommendations("priya@test.edu", false);
        assertEquals(first.getProfileSummary(), second.getProfileSummary());
        verify(groqClient, times(1)).generatePersonalizedRecommendations(anyMap(), anyList());
    }
}
