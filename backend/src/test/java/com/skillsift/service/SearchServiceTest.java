package com.skillsift.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillsift.client.YouTubeClient;
import com.skillsift.dto.CourseResult;
import com.skillsift.exception.ApiException;
import com.skillsift.model.SearchCache;
import com.skillsift.repository.SearchCacheRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SearchServiceTest {

    @Mock
    private SearchCacheRepository searchCacheRepository;
    @Mock
    private YouTubeClient youTubeClient;
    @Mock
    private RankingService rankingService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private SearchService searchService;

    @BeforeEach
    void setUp() {
        searchService = new SearchService(searchCacheRepository, youTubeClient, rankingService, objectMapper);
    }

    @Test
    void rejectsBlankAndOverlongQueries() {
        ApiException blankEx = assertThrows(ApiException.class, () -> searchService.search("   ", "All", "en"));
        assertEquals(400, blankEx.getStatus());

        String longQuery = "a".repeat(201);
        ApiException longEx = assertThrows(ApiException.class, () -> searchService.search(longQuery, "All", "en"));
        assertEquals(400, longEx.getStatus());
    }

    @Test
    void returnsFreshCacheWithoutCallingYouTube() throws Exception {
        CourseResult cachedCourse = new CourseResult("v1", "Cached Course", "Chan", 100L, 600L, "t", "All Levels", "English", "AI reason", "2025-01-01");
        SearchCache cacheEntry = new SearchCache("python:all:en", objectMapper.writeValueAsString(List.of(cachedCourse)));
        cacheEntry.setCachedAt(LocalDateTime.now().minusHours(1));

        when(searchCacheRepository.findByCacheKey("python:all:en")).thenReturn(Optional.of(cacheEntry));

        List<CourseResult> results = searchService.search("  Python ", "All", "en");

        assertEquals(1, results.size());
        assertEquals("v1", results.get(0).getVideoId());
        verifyNoInteractions(youTubeClient);
    }

    @Test
    void servesStaleCacheOnQuotaErrorAndPropagates429WhenNoCache() throws Exception {
        CourseResult staleCourse = new CourseResult("v2", "Stale Cached", "Chan", 100L, 600L, "t", "All Levels", "English", "AI", "2025-01-01");
        SearchCache staleEntry = new SearchCache("dsa:all:en", objectMapper.writeValueAsString(List.of(staleCourse)));
        staleEntry.setCachedAt(LocalDateTime.now().minusHours(48));

        when(searchCacheRepository.findByCacheKey("dsa:all:en")).thenReturn(Optional.of(staleEntry));
        when(youTubeClient.searchCourses("dsa", "all", "en")).thenThrow(new ApiException(429, "Quota exceeded"));

        List<CourseResult> fallback = searchService.search("dsa", "all", "en");
        assertEquals(1, fallback.size());
        assertEquals("v2", fallback.get(0).getVideoId());

        when(searchCacheRepository.findByCacheKey("rust:all:en")).thenReturn(Optional.empty());
        when(youTubeClient.searchCourses("rust", "all", "en")).thenThrow(new ApiException(429, "Quota exceeded"));

        ApiException quotaEx = assertThrows(ApiException.class, () -> searchService.search("rust", "all", "en"));
        assertEquals(429, quotaEx.getStatus());
    }
}
