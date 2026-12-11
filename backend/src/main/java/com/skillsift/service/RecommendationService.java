package com.skillsift.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillsift.client.GroqClient;
import com.skillsift.dto.CourseResult;
import com.skillsift.dto.RecommendationCategoryDto;
import com.skillsift.dto.RecommendationsResponseDto;
import com.skillsift.dto.RecommendedCourseDto;
import com.skillsift.exception.ApiException;
import com.skillsift.model.*;
import com.skillsift.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);
    private static final long CACHE_TTL_MS = 5 * 60_000L;
    private static final int MAX_CACHE_ENTRIES = 500;

    private final UserRepository userRepository;
    private final ProfileService profileService;
    private final WatchHistoryRepository watchHistoryRepository;
    private final PlaylistRepository playlistRepository;
    private final PlaylistItemRepository playlistItemRepository;
    private final StudySessionRepository studySessionRepository;
    private final SearchCacheRepository searchCacheRepository;
    private final VerifiedCatalogProvider catalogProvider;
    private final GroqClient groqClient;
    private final ObjectMapper objectMapper;

    private record CachedRec(long timestamp, String signature, RecommendationsResponseDto response) {}
    private final Map<Long, CachedRec> userRecCache = new ConcurrentHashMap<>();

    private static class CandidateCourse {
        String videoId;
        String title;
        String channelTitle;
        String thumbnailUrl;
        Long views;
        Long durationSeconds;
        boolean durationEstimated;
        String level;
        String language;
        String category;
        String source;
        String prerequisites;
        List<String> tags = new ArrayList<>();
        List<String> nextVideoIds = new ArrayList<>();
        String adaptationSignal;
    }

    public RecommendationService(
            UserRepository userRepository,
            ProfileService profileService,
            WatchHistoryRepository watchHistoryRepository,
            PlaylistRepository playlistRepository,
            PlaylistItemRepository playlistItemRepository,
            StudySessionRepository studySessionRepository,
            SearchCacheRepository searchCacheRepository,
            VerifiedCatalogProvider catalogProvider,
            GroqClient groqClient,
            ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.profileService = profileService;
        this.watchHistoryRepository = watchHistoryRepository;
        this.playlistRepository = playlistRepository;
        this.playlistItemRepository = playlistItemRepository;
        this.studySessionRepository = studySessionRepository;
        this.searchCacheRepository = searchCacheRepository;
        this.catalogProvider = catalogProvider;
        this.groqClient = groqClient;
        this.objectMapper = objectMapper;
    }

    public void invalidateUserCache(Long userId) {
        if (userId != null) {
            userRecCache.remove(userId);
        }
    }

    public RecommendationsResponseDto getRecommendations(String email, boolean forceRefresh) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ApiException(404, "User not found"));

        LearningPreferences prefs = profileService.getOrInitPreferences(user.getId());
        List<WatchHistory> history = watchHistoryRepository.findByUserIdOrderByWatchedAtDesc(user.getId());
        List<Playlist> playlists = playlistRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        List<PlaylistItem> savedItems = playlists.isEmpty()
                ? Collections.emptyList()
                : playlistItemRepository.findByPlaylistIdInOrderByAddedAtDesc(
                        playlists.stream().map(Playlist::getId).toList());
        List<StudySession> sessions = studySessionRepository
                .findByUserIdOrderByScheduledDateAscSessionOrderAsc(user.getId());

        String signature = buildStateSignature(prefs, history, savedItems, sessions);
        if (!forceRefresh) {
            CachedRec cached = userRecCache.get(user.getId());
            if (cached != null
                    && System.currentTimeMillis() - cached.timestamp() < CACHE_TTL_MS
                    && cached.signature().equals(signature)) {
                return cached.response();
            }
        }

        // 1. Build verified candidate pool from catalog + real YouTube cache + saved/history items
        Map<String, CandidateCourse> pool = buildCandidatePool(history, savedItems);

        // 2. Analyze observed student progress & struggle signals
        Set<String> completedIds = history.stream()
                .filter(WatchHistory::isCompleted)
                .map(WatchHistory::getVideoId)
                .collect(Collectors.toSet());

        // Also mark courses where all study sessions were completed
        Map<String, List<StudySession>> sessionsByVideo = sessions.stream()
                .filter(s -> s.getVideoId() != null && !s.getVideoId().isBlank())
                .collect(Collectors.groupingBy(StudySession::getVideoId));
        sessionsByVideo.forEach((vid, list) -> {
            if (!list.isEmpty() && list.stream().allMatch(s -> "COMPLETED".equals(s.getStatus()))) {
                completedIds.add(vid);
            }
        });

        List<WatchHistory> incompleteHistory = history.stream()
                .filter(h -> !completedIds.contains(h.getVideoId()))
                .toList();

        List<StudySession> missedSessions = sessions.stream()
                .filter(s -> "MISSED".equals(s.getStatus()) || "SKIPPED".equals(s.getStatus()))
                .toList();
        List<StudySession> overtimeSessions = sessions.stream()
                .filter(s -> "COMPLETED".equals(s.getStatus())
                        && s.getActualMinutes() != null
                        && s.getEstimatedMinutes() != null
                        && s.getActualMinutes() > s.getEstimatedMinutes() * 1.4)
                .toList();

        Set<String> struggleTokens = extractStruggleTokens(missedSessions, overtimeSessions);
        Set<String> interestTokens = tokenize(prefs.getInterests() + " " + prefs.getSkills() + " " + prefs.getLearningGoal());

        // 3. Build categorized recommendations without repeating videos across categories
        Set<String> usedIds = new LinkedHashSet<>();
        Map<String, List<CandidateCourse>> categorySelections = new LinkedHashMap<>();

        // Category A: Continue Your Learning Path
        List<CandidateCourse> continueList = new ArrayList<>();
        for (WatchHistory h : incompleteHistory) {
            if (usedIds.add(h.getVideoId())) {
                CandidateCourse c = pool.get(h.getVideoId());
                if (c != null) {
                    c.adaptationSignal = "Resume where you left off in watch history";
                    continueList.add(c);
                }
            }
            if (continueList.size() >= 4) break;
        }
        for (PlaylistItem item : savedItems) {
            if (continueList.size() >= 4) break;
            if (!completedIds.contains(item.getVideoId()) && usedIds.add(item.getVideoId())) {
                CandidateCourse c = pool.get(item.getVideoId());
                if (c != null) {
                    c.adaptationSignal = "Saved in your playlist — not yet completed";
                    continueList.add(c);
                }
            }
        }
        if (!continueList.isEmpty()) {
            categorySelections.put("continue_learning", continueList);
        }

        // Category B: Next Best Course (logical follow-ups after completed courses, including category/tier progression)
        List<CandidateCourse> nextBestList = new ArrayList<>();
        for (String compId : completedIds) {
            CandidateCourse completedCourse = pool.get(compId);
            if (completedCourse == null) continue;
            for (String nextId : completedCourse.nextVideoIds) {
                if (!completedIds.contains(nextId) && usedIds.add(nextId)) {
                    CandidateCourse nextCourse = pool.get(nextId);
                    if (nextCourse != null) {
                        nextCourse.adaptationSignal = "Logical next step after completing \"" + completedCourse.title + "\"";
                        nextBestList.add(nextCourse);
                    }
                }
                if (nextBestList.size() >= 3) break;
            }
            if (nextBestList.size() >= 3) break;
        }
        // Fallback progression for completed YouTube/custom courses without explicit nextVideoIds
        if (nextBestList.size() < 2 && !completedIds.isEmpty()) {
            for (String compId : completedIds) {
                CandidateCourse completedCourse = pool.get(compId);
                if (completedCourse == null) continue;
                Set<String> completedTokens = tokenize(completedCourse.title + " " + String.join(" ", completedCourse.tags));
                List<CandidateCourse> tierMatches = pool.values().stream()
                        .filter(c -> !completedIds.contains(c.videoId) && !usedIds.contains(c.videoId))
                        .filter(c -> {
                            boolean sameDomain = completedCourse.category != null && completedCourse.category.equals(c.category);
                            boolean jsToWeb = completedTokens.contains("javascript") && "web".equals(c.category);
                            boolean pyToAiOrDsa = completedTokens.contains("python") && ("ai".equals(c.category) || "dsa".equals(c.category));
                            boolean topicOverlap = countTokenHits(c, completedTokens) > 0;
                            boolean nextStage = !"Beginner".equalsIgnoreCase(c.level) || jsToWeb || pyToAiOrDsa;
                            return (sameDomain || jsToWeb || pyToAiOrDsa || topicOverlap) && nextStage;
                        })
                        .sorted((a, b) -> Integer.compare(
                                scoreCourseForStudent(b, prefs, interestTokens, completedIds, pool),
                                scoreCourseForStudent(a, prefs, interestTokens, completedIds, pool)))
                        .toList();
                for (CandidateCourse nextCourse : tierMatches) {
                    if (usedIds.add(nextCourse.videoId)) {
                        nextCourse.adaptationSignal = "Next progression stage building on \"" + completedCourse.title + "\"";
                        nextBestList.add(nextCourse);
                    }
                    if (nextBestList.size() >= 3) break;
                }
                if (nextBestList.size() >= 3) break;
            }
        }
        if (!nextBestList.isEmpty()) {
            categorySelections.put("next_best_course", nextBestList);
        }

        // Category C: Improve Your Weak Areas (only when observed misses/overtime exist)
        List<CandidateCourse> weakAreaList = new ArrayList<>();
        if (!struggleTokens.isEmpty()) {
            Set<String> struggledCategories = new HashSet<>();
            for (StudySession ms : missedSessions) {
                if (ms.getCourseTitle() != null) struggledCategories.add(inferCategory(ms.getCourseTitle()));
            }
            for (StudySession os : overtimeSessions) {
                if (os.getCourseTitle() != null) struggledCategories.add(inferCategory(os.getCourseTitle()));
            }
            List<CandidateCourse> foundational = pool.values().stream()
                    .filter(c -> !completedIds.contains(c.videoId) && !usedIds.contains(c.videoId))
                    .filter(c -> "Beginner".equalsIgnoreCase(c.level))
                    .sorted((a, b) -> {
                        int aScore = countTokenHits(a, struggleTokens) * 20
                                + (struggledCategories.contains(a.category) ? 15 : 0)
                                + countTokenHits(a, interestTokens) * 5;
                        int bScore = countTokenHits(b, struggleTokens) * 20
                                + (struggledCategories.contains(b.category) ? 15 : 0)
                                + countTokenHits(b, interestTokens) * 5;
                        return Integer.compare(bScore, aScore);
                    })
                    .toList();
            for (CandidateCourse c : foundational) {
                boolean directMatch = countTokenHits(c, struggleTokens) > 0 || struggledCategories.contains(c.category);
                if (directMatch || (weakAreaList.isEmpty() && countTokenHits(c, interestTokens) > 0)) {
                    if (usedIds.add(c.videoId)) {
                        c.adaptationSignal = !missedSessions.isEmpty()
                                ? "Foundational track suggested after " + missedSessions.size() + " missed/skipped session(s)"
                                : "Paced foundational option after longer-than-estimated study sessions";
                        weakAreaList.add(c);
                    }
                }
                if (weakAreaList.size() >= 3) break;
            }
        }
        if (!weakAreaList.isEmpty()) {
            categorySelections.put("improve_weak_areas", weakAreaList);
        }

        // Category E (prioritized earlier when learner prefers short sessions or has <=30m daily budget)
        boolean prefersCompact = "short".equalsIgnoreCase(prefs.getPreferredDuration())
                || prefs.getDailyStudyMinutes() <= 30;
        List<CandidateCourse> quickList = prefersCompact
                ? selectQuickSessions(pool, prefs, completedIds, usedIds)
                : Collections.emptyList();

        // Category D: Recommended for You (multi-factor weighted scoring + category diversity)
        List<CandidateCourse> remainingForRecs = new ArrayList<>(pool.values().stream()
                .filter(c -> !completedIds.contains(c.videoId) && !usedIds.contains(c.videoId))
                .toList());
        List<CandidateCourse> recommendedForYou = new ArrayList<>();
        Map<String, Integer> chosenCategoryCounts = new HashMap<>();
        while (recommendedForYou.size() < 4 && !remainingForRecs.isEmpty()) {
            CandidateCourse best = null;
            int bestAdjusted = Integer.MIN_VALUE;
            for (CandidateCourse c : remainingForRecs) {
                int baseScore = scoreCourseForStudent(c, prefs, interestTokens, completedIds, pool);
                int catCount = chosenCategoryCounts.getOrDefault(c.category != null ? c.category : "general", 0);
                // Encourage category diversity after 1st pick in same category
                int diversityAdjusted = baseScore - (catCount * 18);
                if (diversityAdjusted > bestAdjusted) {
                    bestAdjusted = diversityAdjusted;
                    best = c;
                }
            }
            if (best == null) break;
            remainingForRecs.remove(best);
            if (usedIds.add(best.videoId)) {
                recommendedForYou.add(best);
                String catKey = best.category != null ? best.category : "general";
                chosenCategoryCounts.merge(catKey, 1, Integer::sum);
            }
        }
        if (!recommendedForYou.isEmpty()) {
            categorySelections.put("recommended_for_you", recommendedForYou);
        }

        if (!prefersCompact) {
            quickList = selectQuickSessions(pool, prefs, completedIds, usedIds);
        }
        if (!quickList.isEmpty()) {
            categorySelections.put("quick_sessions", quickList);
        }

        // Category F: Explore Something New (categories outside recent history & top recommended track)
        Set<String> visitedCategories = history.stream()
                .map(h -> pool.get(h.getVideoId()))
                .filter(Objects::nonNull)
                .map(c -> c.category)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<String> alreadyShownCats = new HashSet<>(chosenCategoryCounts.keySet());
        List<CandidateCourse> exploreCandidates = pool.values().stream()
                .filter(c -> !completedIds.contains(c.videoId) && !usedIds.contains(c.videoId))
                .filter(c -> c.category == null || !visitedCategories.contains(c.category))
                .sorted((a, b) -> {
                    int aNovel = alreadyShownCats.contains(a.category) ? 0 : 100;
                    int bNovel = alreadyShownCats.contains(b.category) ? 0 : 100;
                    int cmp = Integer.compare(bNovel, aNovel);
                    if (cmp != 0) return cmp;
                    return Long.compare(
                            b.views != null ? b.views : 0L,
                            a.views != null ? a.views : 0L);
                })
                .limit(3)
                .toList();
        List<CandidateCourse> exploreList = new ArrayList<>();
        for (CandidateCourse c : exploreCandidates) {
            if (usedIds.add(c.videoId)) {
                exploreList.add(c);
            }
        }
        if (!exploreList.isEmpty()) {
            categorySelections.put("explore_new", exploreList);
        }

        // 4. Enrich with Groq AI personalized explanations (anonymized context only)
        List<CandidateCourse> allSelected = categorySelections.values().stream()
                .flatMap(Collection::stream)
                .toList();

        Map<String, Object> anonymizedStudentContext = buildAnonymizedContext(
                prefs, completedIds, incompleteHistory, missedSessions, overtimeSessions, pool);
        List<Map<String, Object>> candidatePayloads = new ArrayList<>();
        categorySelections.forEach((catId, list) -> {
            for (CandidateCourse c : list) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("videoId", c.videoId);
                m.put("title", c.title);
                m.put("channelTitle", c.channelTitle);
                m.put("level", c.level);
                m.put("category", c.category);
                m.put("durationMinutes", c.durationSeconds != null ? Math.max(1, Math.round(c.durationSeconds / 60.0)) : 60);
                m.put("durationEstimated", c.durationEstimated);
                m.put("prerequisites", c.prerequisites != null ? c.prerequisites : "Foundational programming familiarity");
                m.put("tags", c.tags);
                m.put("assignedBucket", catId);
                candidatePayloads.add(m);
            }
        });

        GroqClient.RecommendationAiResult aiResult =
                groqClient.generatePersonalizedRecommendations(anonymizedStudentContext, candidatePayloads);

        // 5. Assemble response DTOs (no empty categories)
        List<RecommendationCategoryDto> categories = new ArrayList<>();
        for (Map.Entry<String, List<CandidateCourse>> entry : categorySelections.entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            List<RecommendedCourseDto> dtos = entry.getValue().stream()
                    .map(c -> toRecommendedDto(c, prefs, aiResult, completedIds, pool))
                    .toList();
            categories.add(new RecommendationCategoryDto(
                    entry.getKey(),
                    categoryTitle(entry.getKey()),
                    categorySubtitle(entry.getKey(), prefs),
                    dtos
            ));
        }

        RecommendationsResponseDto response = new RecommendationsResponseDto();
        response.setAiGenerated(aiResult.aiGenerated());
        response.setFallbackReason(aiResult.fallbackReason());
        response.setProfileSummary(prefs.getSkillLevel() + " • " + prefs.getLearningGoal()
                + " • " + prefs.getDailyStudyMinutes() + "m/day"
                + (prefs.getInterests() != null && !prefs.getInterests().isBlank() ? " • " + prefs.getInterests() : ""));
        response.setAdaptationSummary(buildAdaptationSummary(completedIds, missedSessions, overtimeSessions));
        response.setCategories(categories);

        if (!allSelected.isEmpty()) {
            if (userRecCache.size() >= MAX_CACHE_ENTRIES) {
                long now = System.currentTimeMillis();
                userRecCache.entrySet().removeIf(e -> now - e.getValue().timestamp() >= CACHE_TTL_MS);
                if (userRecCache.size() >= MAX_CACHE_ENTRIES) {
                    userRecCache.entrySet().stream()
                            .min(Comparator.comparingLong(e -> e.getValue().timestamp()))
                            .map(Map.Entry::getKey)
                            .ifPresent(userRecCache::remove);
                }
            }
            userRecCache.put(user.getId(), new CachedRec(System.currentTimeMillis(), signature, response));
        }
        return response;
    }

    private Map<String, CandidateCourse> buildCandidatePool(List<WatchHistory> history, List<PlaylistItem> savedItems) {
        Map<String, CandidateCourse> pool = new LinkedHashMap<>();

        // 1. Verified baseline catalog
        for (VerifiedCatalogProvider.CatalogCourse cc : catalogProvider.getAll()) {
            CandidateCourse c = new CandidateCourse();
            c.videoId = cc.videoId();
            c.title = cc.title();
            c.channelTitle = cc.channelTitle();
            c.thumbnailUrl = cc.thumbnailUrl();
            c.views = cc.views();
            c.durationSeconds = cc.durationSeconds();
            c.durationEstimated = false;
            c.level = cc.level();
            c.language = cc.language();
            c.category = cc.category();
            c.source = "curated_catalog";
            c.prerequisites = cc.prerequisites();
            c.tags = new ArrayList<>(cc.tags());
            c.nextVideoIds = new ArrayList<>(cc.nextVideoIds());
            pool.put(c.videoId, c);
        }

        // 2. Real YouTube search cache entries
        List<SearchCache> caches = searchCacheRepository.findAll();
        for (SearchCache sc : caches) {
            try {
                List<CourseResult> cachedCourses = objectMapper.readValue(
                        sc.getResponseJson(), new TypeReference<List<CourseResult>>() {});
                for (CourseResult cr : cachedCourses) {
                    if (cr.getVideoId() == null || cr.getVideoId().isBlank()) continue;
                    if (!pool.containsKey(cr.getVideoId())) {
                        CandidateCourse c = new CandidateCourse();
                        c.videoId = cr.getVideoId();
                        c.title = cr.getTitle();
                        c.channelTitle = cr.getChannelTitle();
                        c.thumbnailUrl = cr.getThumbnailUrl();
                        c.views = cr.getViews();
                        c.durationSeconds = cr.getDurationSeconds() != null && cr.getDurationSeconds() > 0
                                ? cr.getDurationSeconds() : 3600L;
                        c.durationEstimated = cr.getDurationSeconds() == null || cr.getDurationSeconds() <= 0;
                        c.level = cr.getLevel() != null ? cr.getLevel() : "Beginner";
                        c.language = cr.getLanguage() != null ? cr.getLanguage() : "English";
                        c.category = inferCategory(cr.getTitle());
                        c.source = "youtube_cache";
                        c.tags = new ArrayList<>(tokenize(cr.getTitle() + " " + cr.getChannelTitle()));
                        pool.put(c.videoId, c);
                    }
                }
            } catch (Exception e) {
                log.debug("Skipping unparseable search cache entry: {}", e.getMessage());
            }
        }

        // 3. Saved playlist items (only if not already in pool)
        for (PlaylistItem item : savedItems) {
            if (item.getVideoId() != null && !pool.containsKey(item.getVideoId())) {
                CandidateCourse c = new CandidateCourse();
                c.videoId = item.getVideoId();
                c.title = item.getTitle();
                c.channelTitle = item.getChannelTitle();
                c.thumbnailUrl = item.getThumbnailUrl();
                c.durationSeconds = 3600L;
                c.durationEstimated = true;
                c.level = "All Levels";
                c.language = "English";
                c.category = inferCategory(item.getTitle());
                c.source = "saved_playlist";
                c.tags = new ArrayList<>(tokenize(item.getTitle()));
                pool.put(c.videoId, c);
            }
        }

        // 4. Watch history items
        for (WatchHistory h : history) {
            if (h.getVideoId() != null && !pool.containsKey(h.getVideoId())) {
                CandidateCourse c = new CandidateCourse();
                c.videoId = h.getVideoId();
                c.title = h.getTitle();
                c.channelTitle = h.getChannelTitle();
                c.thumbnailUrl = h.getThumbnailUrl();
                c.durationSeconds = 3600L;
                c.durationEstimated = true;
                c.level = "All Levels";
                c.language = "English";
                c.category = inferCategory(h.getTitle());
                c.source = "watch_history";
                c.tags = new ArrayList<>(tokenize(h.getTitle()));
                pool.put(c.videoId, c);
            }
        }

        return pool;
    }

    /**
     * Weighted scoring (0-100 scale): Goal (25%) + Level (20%) + Interests (15%)
     * + Progression (15%) + Duration (10%) + Prerequisites (10%) + Metadata/Popularity (5%).
     */
    private int scoreCourseForStudent(
            CandidateCourse c,
            LearningPreferences prefs,
            Set<String> interestTokens,
            Set<String> completedIds,
            Map<String, CandidateCourse> pool) {
        int score = 0;

        // 1. Learning Goal Alignment (up to 25 pts — explicit goal tokens weigh more than domain synonyms)
        Set<String> explicitGoalTokens = tokenize(prefs.getLearningGoal());
        Set<String> domainSynonyms = expandGoalTokens(prefs.getLearningGoal());
        domainSynonyms.removeAll(explicitGoalTokens);
        int goalPts = countTokenHits(c, explicitGoalTokens) * 12 + countTokenHits(c, domainSynonyms) * 4;
        score += Math.min(25, goalPts);

        // 2. Skill Level Suitability (up to 20 pts; penalize wide mismatch)
        String targetLevel = prefs.getSkillLevel() != null ? prefs.getSkillLevel().toLowerCase(Locale.ROOT) : "beginner";
        String courseLevel = c.level != null ? c.level.toLowerCase(Locale.ROOT) : "all";
        if (courseLevel.equals(targetLevel) || "all levels".equals(courseLevel)) {
            score += 20;
        } else if ("beginner".equals(targetLevel)) {
            if ("intermediate".equals(courseLevel)) score += 6;
            else if ("advanced".equals(courseLevel)) score -= 12;
        } else if ("intermediate".equals(targetLevel)) {
            if ("beginner".equals(courseLevel)) score += 10;
            else if ("advanced".equals(courseLevel)) score += 11;
        } else if ("advanced".equals(targetLevel)) {
            if ("intermediate".equals(courseLevel)) score += 14;
            else if ("beginner".equals(courseLevel)) score -= 8;
        }

        // 3. Interest & Existing Skill Overlap (up to 15 pts)
        Set<String> pureInterests = tokenize(prefs.getInterests());
        score += Math.min(15, countTokenHits(c, pureInterests.isEmpty() ? interestTokens : pureInterests) * 8);

        // 4. Learning Progression (up to 15 pts)
        int progressionPts = 0;
        for (String compId : completedIds) {
            CandidateCourse comp = pool.get(compId);
            if (comp == null) continue;
            if (comp.nextVideoIds.contains(c.videoId)) {
                progressionPts = 15;
                break;
            }
            if (comp.category != null && comp.category.equals(c.category)
                    && !"beginner".equals(courseLevel)) {
                progressionPts = Math.max(progressionPts, 10);
            }
        }
        score += progressionPts;

        // 5. Duration & Daily Budget Suitability (up to 10 pts)
        long secs = c.durationSeconds != null ? c.durationSeconds : 3600L;
        String prefDur = prefs.getPreferredDuration() != null ? prefs.getPreferredDuration() : "any";
        boolean tightDaily = prefs.getDailyStudyMinutes() <= 30;
        if ("short".equals(prefDur) || (tightDaily && "any".equals(prefDur))) {
            if (secs <= 2700) score += 10;
            else if (secs <= 9000) score += 5;
            else if (secs > 18000) score -= 4;
        } else if ("medium".equals(prefDur)) {
            if (secs >= 1800 && secs <= 10800) score += 10;
            else score += 4;
        } else if ("long".equals(prefDur)) {
            if (secs > 10800) score += 10;
            else score += 3;
        } else {
            score += 6;
        }

        // 6. Prerequisite Suitability (up to 10 pts)
        String prereq = c.prerequisites != null ? c.prerequisites.toLowerCase(Locale.ROOT) : "";
        Set<String> studentCapabilities = tokenize(prefs.getSkills() + " " + completedIds.stream()
                .map(id -> pool.containsKey(id) ? pool.get(id).title : "")
                .collect(Collectors.joining(" ")));
        if (prereq.isBlank() || prereq.startsWith("none")) {
            score += "beginner".equals(targetLevel) ? 10 : 6;
        } else {
            Set<String> prereqTokens = tokenize(prereq);
            long met = prereqTokens.stream().filter(studentCapabilities::contains).count();
            if (!prereqTokens.isEmpty() && met > 0) {
                score += 10;
            } else if ("beginner".equals(targetLevel) && "advanced".equals(courseLevel)) {
                score -= 6;
            } else {
                score += 4;
            }
        }

        // 7. Verified Metadata & Popularity Tie-Breaker (up to 5 pts)
        if (!c.durationEstimated && c.views != null && c.views > 1_000_000L) {
            score += 5;
        } else if (!c.durationEstimated) {
            score += 3;
        }

        return score;
    }

    private Set<String> expandGoalTokens(String goal) {
        Set<String> tokens = new HashSet<>(tokenize(goal));
        if (goal == null) return tokens;
        String lower = goal.toLowerCase(Locale.ROOT);
        if (lower.contains("web") || lower.contains("full") || lower.contains("frontend") || lower.contains("backend")) {
            tokens.addAll(List.of("web", "react", "node", "javascript", "fullstack", "spring", "backend", "api"));
        }
        if (lower.contains("machine learning") || lower.contains("ml") || lower.contains("ai") || lower.contains("data")) {
            tokens.addAll(List.of("ai", "ml", "machine", "learning", "neural", "python", "llm", "genai"));
        }
        if (lower.contains("placement") || lower.contains("interview") || lower.contains("dsa")) {
            tokens.addAll(List.of("dsa", "algorithms", "placements", "interviews", "java", "python", "c++", "cloud"));
        }
        if (lower.contains("cloud") || lower.contains("devops")) {
            tokens.addAll(List.of("aws", "docker", "kubernetes", "cloud", "devops"));
        }
        return tokens;
    }

    private int countTokenHits(CandidateCourse c, Set<String> tokens) {
        if (tokens.isEmpty()) return 0;
        Set<String> courseTokens = tokenize(c.title + " " + c.category + " " + String.join(" ", c.tags));
        int hits = 0;
        for (String t : tokens) {
            if (courseTokens.contains(t)) hits++;
        }
        return hits;
    }

    private Set<String> extractStruggleTokens(List<StudySession> missedSessions, List<StudySession> overtimeSessions) {
        StringBuilder sb = new StringBuilder();
        for (StudySession s : missedSessions) {
            sb.append(' ').append(s.getTitle() != null ? s.getTitle() : "")
              .append(' ').append(s.getCourseTitle() != null ? s.getCourseTitle() : "");
        }
        for (StudySession s : overtimeSessions) {
            sb.append(' ').append(s.getTitle() != null ? s.getTitle() : "")
              .append(' ').append(s.getCourseTitle() != null ? s.getCourseTitle() : "");
        }
        return tokenize(sb.toString());
    }

    private Set<String> tokenize(String text) {
        if (text == null || text.isBlank()) return Collections.emptySet();
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^a-z0-9+]+"))
                .filter(t -> t.length() >= 2)
                .filter(t -> !List.of("and", "the", "for", "with", "full", "course", "tutorial", "from", "to", "in", "of").contains(t))
                .collect(Collectors.toSet());
    }

    private List<CandidateCourse> selectQuickSessions(
            Map<String, CandidateCourse> pool,
            LearningPreferences prefs,
            Set<String> completedIds,
            Set<String> usedIds) {
        boolean prefersCompact = "short".equalsIgnoreCase(prefs.getPreferredDuration())
                || prefs.getDailyStudyMinutes() <= 30;
        long quickMaxSeconds = prefersCompact
                ? Math.max(prefs.getDailyStudyMinutes(), 60) * 60L
                : Math.max(prefs.getDailyStudyMinutes(), 45) * 60L;
        List<CandidateCourse> quickCandidates = pool.values().stream()
                .filter(c -> !completedIds.contains(c.videoId) && !usedIds.contains(c.videoId))
                .filter(c -> c.durationSeconds != null && c.durationSeconds > 0 && c.durationSeconds <= quickMaxSeconds)
                .sorted(Comparator
                        .comparingInt((CandidateCourse c) -> c.durationSeconds <= prefs.getDailyStudyMinutes() * 60L ? 0 : 1)
                        .thenComparingLong(c -> c.durationSeconds))
                .limit(3)
                .toList();
        List<CandidateCourse> quickList = new ArrayList<>();
        for (CandidateCourse c : quickCandidates) {
            if (usedIds.add(c.videoId)) {
                int estMin = (int) Math.max(5, Math.round(c.durationSeconds / 60.0));
                if (estMin <= prefs.getDailyStudyMinutes()) {
                    c.adaptationSignal = "Fits within a single " + prefs.getDailyStudyMinutes() + "m study block (~" + estMin + "m)";
                } else {
                    int blocks = (int) Math.ceil((double) estMin / Math.max(15, prefs.getDailyStudyMinutes()));
                    c.adaptationSignal = "Compact course (~" + estMin + "m) — split cleanly into " + blocks + " focused "
                            + prefs.getDailyStudyMinutes() + "m session(s)";
                }
                quickList.add(c);
            }
        }
        return quickList;
    }

    private String inferCategory(String title) {
        if (title == null) return "general";
        String t = title.toLowerCase(Locale.ROOT);
        if (t.contains("python") || t.contains("java ") || t.contains("c++") || t.contains("javascript")) return "languages";
        if (t.contains("data structure") || t.contains("algorithm") || t.contains("dsa")) return "dsa";
        if (t.contains("machine learning") || t.contains("neural") || t.contains("ai") || t.contains("llm")) return "ai";
        if (t.contains("react") || t.contains("spring") || t.contains("node") || t.contains("web")) return "web";
        if (t.contains("aws") || t.contains("docker") || t.contains("kubernetes") || t.contains("cloud")) return "cloud";
        return "general";
    }

    private Map<String, Object> buildAnonymizedContext(
            LearningPreferences prefs,
            Set<String> completedIds,
            List<WatchHistory> incompleteHistory,
            List<StudySession> missedSessions,
            List<StudySession> overtimeSessions,
            Map<String, CandidateCourse> pool) {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("skillLevel", prefs.getSkillLevel());
        ctx.put("learningGoal", prefs.getLearningGoal());
        ctx.put("interests", prefs.getInterests());
        ctx.put("skills", prefs.getSkills());
        ctx.put("preferredDuration", prefs.getPreferredDuration());
        ctx.put("dailyStudyMinutes", prefs.getDailyStudyMinutes());
        ctx.put("completedCourses", completedIds.stream()
                .map(id -> pool.containsKey(id) ? pool.get(id).title : id)
                .limit(5)
                .toList());
        ctx.put("inProgressCourses", incompleteHistory.stream()
                .map(WatchHistory::getTitle)
                .limit(5)
                .toList());
        ctx.put("observedMissedSessionsCount", missedSessions.size());
        ctx.put("observedOvertimeSessionsCount", overtimeSessions.size());
        return ctx;
    }

    private RecommendedCourseDto toRecommendedDto(
            CandidateCourse c,
            LearningPreferences prefs,
            GroqClient.RecommendationAiResult aiResult,
            Set<String> completedIds,
            Map<String, CandidateCourse> pool) {
        RecommendedCourseDto dto = new RecommendedCourseDto();
        dto.setVideoId(c.videoId);
        dto.setTitle(c.title);
        dto.setChannelTitle(c.channelTitle);
        dto.setThumbnailUrl(c.thumbnailUrl);
        dto.setViews(c.views);
        dto.setDurationSeconds(c.durationSeconds);
        dto.setDurationEstimated(c.durationEstimated);
        long secs = c.durationSeconds != null ? c.durationSeconds : 3600L;
        dto.setEstimatedMinutes((int) Math.max(5, Math.round(secs / 60.0)));
        dto.setLevel(c.level);
        dto.setLanguage(c.language);
        dto.setCategory(c.category);
        dto.setSource(c.source);
        dto.setAdaptationSignal(c.adaptationSignal);

        GroqClient.RecommendationInsight insight = aiResult.insights().get(c.videoId);
        if (aiResult.aiGenerated() && insight != null) {
            dto.setWhyRecommended(insight.why());
            dto.setSupportsGoal(!insight.supportsGoal().isBlank() ? insight.supportsGoal() : prefs.getLearningGoal());
            dto.setPrerequisites(!insight.prerequisites().isBlank() ? insight.prerequisites() : c.prerequisites);
            dto.setAiGenerated(true);
        } else {
            dto.setWhyRecommended(buildDeterministicWhy(c, prefs, completedIds, pool));
            dto.setSupportsGoal(prefs.getLearningGoal());
            dto.setPrerequisites(c.prerequisites != null ? c.prerequisites : "Foundational programming familiarity");
            dto.setAiGenerated(false);
        }

        return dto;
    }

    private String buildDeterministicWhy(
            CandidateCourse c,
            LearningPreferences prefs,
            Set<String> completedIds,
            Map<String, CandidateCourse> pool) {
        StringBuilder sb = new StringBuilder();
        if (c.adaptationSignal != null && !c.adaptationSignal.isBlank()) {
            sb.append(c.adaptationSignal).append(". ");
        } else if (prefs.getInterests() != null && !prefs.getInterests().isBlank()) {
            sb.append("Aligned with your interests in ").append(prefs.getInterests()).append(". ");
        } else {
            sb.append("Recommended for your ").append(prefs.getSkillLevel()).append(" track. ");
        }

        String courseLevel = c.level != null ? c.level : "All Levels";
        sb.append(courseLevel).append(" difficulty suits your ")
                .append(prefs.getSkillLevel()).append(" level and supports \"")
                .append(prefs.getLearningGoal()).append("\"");

        if (!c.tags.isEmpty()) {
            sb.append(" (focus: ").append(String.join(", ", c.tags.stream().limit(3).toList())).append(")");
        }

        int estMin = (int) Math.max(5, Math.round((c.durationSeconds != null ? c.durationSeconds : 3600L) / 60.0));
        int sessionsNeeded = Math.max(1, (int) Math.ceil((double) estMin / Math.max(15, prefs.getDailyStudyMinutes())));
        sb.append(". Est. ~").append(estMin).append("m").append(c.durationEstimated ? " (est.)" : "")
                .append(" across ~").append(sessionsNeeded)
                .append(sessionsNeeded == 1 ? " session" : " sessions")
                .append(" at ").append(prefs.getDailyStudyMinutes()).append("m/day.");
        if (c.prerequisites != null && !c.prerequisites.isBlank()) {
            sb.append(" Prerequisites: ").append(c.prerequisites).append(".");
        }
        return sb.toString();
    }

    private String buildAdaptationSummary(
            Set<String> completedIds,
            List<StudySession> missedSessions,
            List<StudySession> overtimeSessions) {
        List<String> notes = new ArrayList<>();
        if (!completedIds.isEmpty()) {
            notes.add("Excluded " + completedIds.size() + " completed course(s) and surfaced logical next steps.");
        }
        if (!missedSessions.isEmpty()) {
            notes.add("Observed " + missedSessions.size() + " missed/skipped session(s); added foundational options.");
        }
        if (!overtimeSessions.isEmpty()) {
            notes.add("Detected " + overtimeSessions.size() + " session(s) taking longer than estimated.");
        }
        return notes.isEmpty() ? null : String.join(" ", notes);
    }

    private String categoryTitle(String id) {
        return switch (id) {
            case "continue_learning" -> "Continue Your Learning Path";
            case "next_best_course" -> "Next Best Course";
            case "improve_weak_areas" -> "Improve Your Weak Areas";
            case "recommended_for_you" -> "Recommended for You";
            case "quick_sessions" -> "Quick Learning Sessions";
            case "explore_new" -> "Explore Something New";
            default -> "Recommendations";
        };
    }

    private String categorySubtitle(String id, LearningPreferences prefs) {
        return switch (id) {
            case "continue_learning" -> "Pick up unfinished courses from your watch history and playlists.";
            case "next_best_course" -> "Logical next courses building on what you have already completed.";
            case "improve_weak_areas" -> "Foundational alternatives adapted from missed or overtime study sessions.";
            case "recommended_for_you" -> "Personalized for " + prefs.getSkillLevel() + " level • " + prefs.getLearningGoal();
            case "quick_sessions" -> "Focused courses that fit within your " + prefs.getDailyStudyMinutes() + "m daily study budget.";
            case "explore_new" -> "Expand into topics outside your recent watch history.";
            default -> "";
        };
    }

    private String buildStateSignature(
            LearningPreferences prefs,
            List<WatchHistory> history,
            List<PlaylistItem> savedItems,
            List<StudySession> sessions) {
        String historyDigest = history.stream()
                .limit(10)
                .map(h -> h.getVideoId() + ":" + h.isCompleted())
                .collect(Collectors.joining(","));
        String savedDigest = savedItems.stream()
                .limit(10)
                .map(PlaylistItem::getVideoId)
                .collect(Collectors.joining(","));
        long overtimeCount = sessions.stream()
                .filter(s -> "COMPLETED".equals(s.getStatus())
                        && s.getActualMinutes() != null
                        && s.getEstimatedMinutes() != null
                        && s.getActualMinutes() > s.getEstimatedMinutes() * 1.4)
                .count();

        return String.join("|",
                String.valueOf(prefs.getInterests()),
                String.valueOf(prefs.getSkills()),
                String.valueOf(prefs.getSkillLevel()),
                String.valueOf(prefs.getLearningGoal()),
                String.valueOf(prefs.getPreferredDuration()),
                String.valueOf(prefs.getDailyStudyMinutes()),
                String.valueOf(prefs.getPreferredStudyDays()),
                String.valueOf(prefs.getUpdatedAt()),
                String.valueOf(history.size()),
                historyDigest,
                String.valueOf(savedItems.size()),
                savedDigest,
                String.valueOf(sessions.stream().filter(s -> "COMPLETED".equals(s.getStatus())).count()),
                String.valueOf(sessions.stream().filter(s -> "MISSED".equals(s.getStatus())).count()),
                String.valueOf(sessions.stream().filter(s -> "SKIPPED".equals(s.getStatus())).count()),
                String.valueOf(overtimeCount)
        );
    }
}
