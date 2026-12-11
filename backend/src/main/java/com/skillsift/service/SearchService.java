package com.skillsift.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillsift.client.YouTubeClient;
import com.skillsift.dto.CourseResult;
import com.skillsift.exception.ApiException;
import com.skillsift.model.SearchCache;
import com.skillsift.repository.SearchCacheRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class SearchService {

    private static final Logger log = LoggerFactory.getLogger(SearchService.class);
    private static final long CACHE_TTL_HOURS = 24;
    private static final int MAX_QUERY_LENGTH = 200;

    private final SearchCacheRepository searchCacheRepository;
    private final YouTubeClient youTubeClient;
    private final RankingService rankingService;
    private final ObjectMapper objectMapper;

    public SearchService(SearchCacheRepository searchCacheRepository,
                         YouTubeClient youTubeClient,
                         RankingService rankingService,
                         ObjectMapper objectMapper) {
        this.searchCacheRepository = searchCacheRepository;
        this.youTubeClient = youTubeClient;
        this.rankingService = rankingService;
        this.objectMapper = objectMapper;
    }

    public List<CourseResult> search(String query, String level, String lang) {
        String cleanQuery = (query != null ? query.trim().toLowerCase(Locale.ROOT) : "");
        if (cleanQuery.isBlank()) {
            throw new ApiException(400, "Search query cannot be empty");
        }
        if (cleanQuery.length() > MAX_QUERY_LENGTH) {
            throw new ApiException(400, "Search query is too long (max 200 characters)");
        }

        String cleanLevel = (level != null && !level.isBlank() ? level.trim().toLowerCase(Locale.ROOT) : "all");
        String cleanLang = (lang != null && !lang.isBlank() ? lang.trim().toLowerCase(Locale.ROOT) : "en");
        String cacheKey = cleanQuery + ":" + cleanLevel + ":" + cleanLang;

        // 1. Check cache to preserve API quota
        Optional<SearchCache> cached = searchCacheRepository.findByCacheKey(cacheKey);
        if (cached.isPresent()) {
            SearchCache entry = cached.get();
            if (entry.getCachedAt().isAfter(LocalDateTime.now().minusHours(CACHE_TTL_HOURS))) {
                try {
                    log.info("Cache HIT for query '{}'", cacheKey);
                    return objectMapper.readValue(entry.getResponseJson(), new TypeReference<List<CourseResult>>() {});
                } catch (Exception e) {
                    log.error("Failed to parse cached response: {}", e.getMessage());
                }
            }
        }

        // 2. Fetch fresh from YouTube API (serve stale cache only on quota exhaustion if available)
        log.info("Cache MISS for query '{}'. Fetching from YouTube...", cacheKey);
        List<CourseResult> rawResults;
        try {
            rawResults = youTubeClient.searchCourses(cleanQuery, cleanLevel, cleanLang);
        } catch (ApiException ex) {
            if (ex.getStatus() == 429 && cached.isPresent()) {
                try {
                    log.warn("YouTube quota exceeded; serving stale cached results for '{}'", cacheKey);
                    return objectMapper.readValue(cached.get().getResponseJson(), new TypeReference<List<CourseResult>>() {});
                } catch (Exception ignored) {
                    // fall through to throwing original 429
                }
            }
            throw ex;
        }

        // 3. AI Rank and generate reasons
        List<CourseResult> rankedResults = rankingService.rankAndExplain(cleanQuery, cleanLevel, rawResults);

        // 4. Save non-empty results to cache
        if (!rankedResults.isEmpty()) {
            try {
                String json = objectMapper.writeValueAsString(rankedResults);
                SearchCache cacheEntry = cached.orElse(new SearchCache());
                cacheEntry.setCacheKey(cacheKey);
                cacheEntry.setResponseJson(json);
                cacheEntry.setCachedAt(LocalDateTime.now());
                searchCacheRepository.save(cacheEntry);
            } catch (Exception e) {
                log.error("Failed to save search results to cache: {}", e.getMessage());
            }
        }

        return rankedResults;
    }
}
