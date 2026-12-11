package com.skillsift.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillsift.dto.CourseResult;
import com.skillsift.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

@Component
public class YouTubeClient {

    private static final Logger log = LoggerFactory.getLogger(YouTubeClient.class);
    private static final String YOUTUBE_API_BASE = "https://www.googleapis.com/youtube/v3";

    private final String apiKey;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    @Autowired
    public YouTubeClient(@Value("${youtube.api.key:}") String apiKey, ObjectMapper objectMapper) {
        this.apiKey = apiKey;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(4));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        this.restClient = RestClient.builder().baseUrl(YOUTUBE_API_BASE).requestFactory(requestFactory).build();
    }

    // Package-private constructor for testing with MockRestServiceServer / custom RestClient
    YouTubeClient(String apiKey, RestClient restClient, ObjectMapper objectMapper) {
        this.apiKey = apiKey;
        this.restClient = restClient;
        this.objectMapper = objectMapper;
    }

    public List<CourseResult> searchCourses(String query, String level, String lang) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("YOUTUBE_API_KEY is not configured.");
            throw new ApiException(503, "YouTube search is unavailable because YOUTUBE_API_KEY is not configured on the server.");
        }

        if (query == null || query.isBlank()) {
            throw new ApiException(400, "Search query cannot be empty");
        }

        try {
            String levelKeyword = "";
            if (level != null) {
                switch (level.trim().toLowerCase(Locale.ROOT)) {
                    case "advanced" -> levelKeyword = " advanced deep dive architecture internals mastery";
                    case "intermediate" -> levelKeyword = " intermediate real-world practical project";
                    case "beginner" -> levelKeyword = " complete beginners scratch crash course";
                    default -> levelKeyword = " full course tutorial";
                }
            }

            String targetLang = (lang != null && !lang.isBlank() ? lang.trim().toLowerCase(Locale.ROOT) : "en");
            String langKeyword = switch (targetLang) {
                case "hi" -> " in Hindi हिंदी";
                case "te" -> " in Telugu తెలుగు";
                case "ta" -> " in Tamil தமிழ்";
                case "kn" -> " in Kannada ಕನ್ನಡ";
                default -> "";
            };

            String searchTerms = URLEncoder.encode(
                    query.trim() + levelKeyword + langKeyword,
                    StandardCharsets.UTF_8
            );

            // Fetch up to 15 video candidates without capping at 20 minutes so full-length courses appear
            String searchUri = "/search?part=snippet&maxResults=15&type=video&q="
                    + searchTerms
                    + "&relevanceLanguage=" + URLEncoder.encode(targetLang, StandardCharsets.UTF_8)
                    + "&key=" + URLEncoder.encode(apiKey, StandardCharsets.UTF_8);

            String searchResponse = restClient.get().uri(searchUri).retrieve().body(String.class);
            JsonNode searchRoot = objectMapper.readTree(searchResponse);
            JsonNode items = searchRoot.path("items");

            if (!items.isArray() || items.isEmpty()) {
                return Collections.emptyList();
            }

            List<String> videoIds = new ArrayList<>();
            Map<String, CourseResult> resultMap = new LinkedHashMap<>();

            String displayLang = switch (targetLang) {
                case "hi" -> "Hindi";
                case "te" -> "Telugu";
                case "ta" -> "Tamil";
                case "kn" -> "Kannada";
                default -> "English";
            };
            String displayLevel = (level != null && !level.isBlank() && !level.equalsIgnoreCase("all"))
                    ? (Character.toUpperCase(level.trim().charAt(0)) + level.trim().substring(1).toLowerCase(Locale.ROOT))
                    : "All Levels";

            for (JsonNode item : items) {
                String videoId = item.path("id").path("videoId").asText();
                if (videoId != null && !videoId.isBlank()) {
                    videoIds.add(videoId);
                    JsonNode snippet = item.path("snippet");
                    CourseResult cr = new CourseResult();
                    cr.setVideoId(videoId);
                    cr.setTitle(decodeHtmlEntities(snippet.path("title").asText()));
                    cr.setChannelTitle(decodeHtmlEntities(snippet.path("channelTitle").asText()));
                    String thumb = snippet.path("thumbnails").path("high").path("url").asText("");
                    if (thumb.isBlank()) {
                        thumb = snippet.path("thumbnails").path("medium").path("url").asText("");
                    }
                    if (thumb.isBlank()) {
                        thumb = snippet.path("thumbnails").path("default").path("url").asText("");
                    }
                    cr.setThumbnailUrl(thumb);
                    cr.setPublishedAt(snippet.path("publishedAt").asText());
                    cr.setLevel(displayLevel);
                    cr.setLanguage(displayLang);
                    resultMap.put(videoId, cr);
                }
            }

            // Batch fetch video statistics and duration (1 call saves quota)
            if (!videoIds.isEmpty()) {
                String idsParam = String.join(",", videoIds);
                String detailsUri = "/videos?part=contentDetails,statistics&id="
                        + URLEncoder.encode(idsParam, StandardCharsets.UTF_8)
                        + "&key=" + URLEncoder.encode(apiKey, StandardCharsets.UTF_8);
                String detailsResponse = restClient.get().uri(detailsUri).retrieve().body(String.class);
                JsonNode detailsRoot = objectMapper.readTree(detailsResponse);

                for (JsonNode videoDetail : detailsRoot.path("items")) {
                    String vId = videoDetail.path("id").asText();
                    CourseResult cr = resultMap.get(vId);
                    if (cr != null) {
                        long viewCount = videoDetail.path("statistics").path("viewCount").asLong(0);
                        cr.setViews(viewCount);

                        String isoDuration = videoDetail.path("contentDetails").path("duration").asText();
                        cr.setDurationSeconds(parseIsoDuration(isoDuration));
                    }
                }
            }

            // Exclude confirmed YouTube Shorts (< 3 minutes or tagged #shorts); retain results with missing duration metadata
            return resultMap.values().stream()
                    .filter(c -> {
                        boolean isTooShort = c.getDurationSeconds() != null
                                && c.getDurationSeconds() > 0
                                && c.getDurationSeconds() < 180;
                        boolean hasShortsTag = c.getTitle() != null && c.getTitle().toLowerCase(Locale.ROOT).contains("#shorts");
                        return !isTooShort && !hasShortsTag;
                    })
                    .limit(12)
                    .toList();

        } catch (ApiException e) {
            throw e;
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            String body = e.getResponseBodyAsString();
            log.error("YouTube API HTTP {}: {}", status, e.getStatusText());

            if (status == 429 || (status == 403 && (body.contains("quotaExceeded") || body.contains("dailyLimitExceeded") || body.contains("rateLimitExceeded")))) {
                throw new ApiException(429, "YouTube API daily quota exceeded. Please try again later.");
            }
            if (status == 400 || status == 401 || status == 403) {
                throw new ApiException(502, "YouTube API rejected the request. Please verify server configuration.");
            }
            throw new ApiException(502, "YouTube service returned an error (" + status + "). Please try again.");
        } catch (Exception e) {
            log.error("Error calling YouTube API: {}", e.getMessage());
            throw new ApiException(502, "Failed to reach YouTube Data API. Please try again later.");
        }
    }

    private Long parseIsoDuration(String isoDuration) {
        if (isoDuration == null || isoDuration.isBlank()) {
            return null;
        }
        try {
            return Duration.parse(isoDuration).getSeconds();
        } catch (Exception e) {
            return null;
        }
    }

    private String decodeHtmlEntities(String input) {
        if (input == null || input.isEmpty()) return input;
        return input
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&#x27;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">");
    }
}
