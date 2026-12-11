package com.skillsift.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillsift.dto.CourseExplainRequest;
import com.skillsift.dto.CourseResult;
import com.skillsift.dto.StudyRequest;
import com.skillsift.dto.StudyResponse;
import com.skillsift.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.*;

@Component
public class GroqClient {

    private static final Logger log = LoggerFactory.getLogger(GroqClient.class);
    private static final String GROQ_API_URL = "https://api.groq.com/openai/v1/chat/completions";
    private static final String GROQ_MODEL = "llama-3.1-8b-instant";

    private final String apiKey;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public record RankingResult(Map<String, String> reasons, boolean aiGenerated) {}
    public record RecommendationInsight(String why, String supportsGoal, String prerequisites) {}
    public record RecommendationAiResult(Map<String, RecommendationInsight> insights, boolean aiGenerated, String fallbackReason) {}
    public record SessionLabel(String title, String focusTopic) {}
    public record StudyLabelResult(Map<Integer, SessionLabel> labels, boolean aiGenerated) {}

    @Autowired
    public GroqClient(@Value("${groq.api.key:}") String apiKey, ObjectMapper objectMapper) {
        this.apiKey = apiKey;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(4));
        requestFactory.setReadTimeout(Duration.ofSeconds(12));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    // Package-private constructor for unit testing
    GroqClient(String apiKey, RestClient restClient, ObjectMapper objectMapper) {
        this.apiKey = apiKey;
        this.restClient = restClient;
        this.objectMapper = objectMapper;
    }

    public RankingResult rankAndExplainWithStatus(String query, String level, List<CourseResult> courses) {
        if (courses == null || courses.isEmpty()) {
            return new RankingResult(Collections.emptyMap(), false);
        }

        if (apiKey == null || apiKey.isBlank()) {
            log.warn("GROQ_API_KEY is not configured. Using transparent heuristic fallback for course explanations.");
            return new RankingResult(generateHeuristicExplanations(courses), false);
        }

        try {
            List<Map<String, Object>> courseSummaries = new ArrayList<>();
            for (CourseResult c : courses) {
                Map<String, Object> map = new HashMap<>();
                map.put("videoId", c.getVideoId());
                map.put("title", c.getTitle());
                map.put("channel", c.getChannelTitle());
                map.put("views", c.getViews());
                map.put("durationSeconds", c.getDurationSeconds());
                courseSummaries.add(map);
            }

            Map<String, Object> userInput = new LinkedHashMap<>();
            userInput.put("topic", query);
            userInput.put("level", level);
            userInput.put("courses", courseSummaries);

            String systemPrompt = "You are an academic advisor for college engineering students. "
                    + "Analyze the provided YouTube courses for the requested topic and level. "
                    + "Provide a single concise sentence (max 18 words) explaining why each course is recommended based only on the provided metadata. "
                    + "Return strictly a JSON object mapping each videoId to its explanation string: {\"<videoId>\": \"<reason>\"}.";

            String content = callGroqJson(systemPrompt, objectMapper.writeValueAsString(userInput), 0.3);
            JsonNode reasonsMap = objectMapper.readTree(content);
            if (!reasonsMap.isObject()) {
                throw new IllegalStateException("Groq returned non-object JSON");
            }

            Map<String, String> result = new HashMap<>();
            for (Map.Entry<String, JsonNode> entry : reasonsMap.properties()) {
                if (entry.getValue().isTextual() && !entry.getValue().asText().isBlank()) {
                    result.put(entry.getKey(), entry.getValue().asText().trim());
                }
            }

            if (result.isEmpty()) {
                log.warn("Groq returned empty reasons map. Using transparent heuristic fallback.");
                return new RankingResult(generateHeuristicExplanations(courses), false);
            }

            return new RankingResult(result, true);

        } catch (Exception e) {
            log.warn("Groq ranking failed or timed out: {}. Using transparent heuristic fallback.", e.getMessage());
            return new RankingResult(generateHeuristicExplanations(courses), false);
        }
    }

    public Map<String, String> rankAndExplain(String query, String level, List<CourseResult> courses) {
        return rankAndExplainWithStatus(query, level, courses).reasons();
    }

    public RecommendationAiResult generatePersonalizedRecommendations(
            Map<String, Object> studentContext,
            List<Map<String, Object>> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return new RecommendationAiResult(Collections.emptyMap(), false, "No course candidates available.");
        }
        if (apiKey == null || apiKey.isBlank()) {
            return new RecommendationAiResult(
                    Collections.emptyMap(),
                    false,
                    "GROQ_API_KEY is not configured; using transparent rule-based personalization."
            );
        }

        try {
            Set<String> validVideoIds = new HashSet<>();
            for (Map<String, Object> candidate : candidates) {
                Object id = candidate.get("videoId");
                if (id != null) validVideoIds.add(id.toString());
            }

            Map<String, Object> userPayload = new LinkedHashMap<>();
            userPayload.put("student", studentContext);
            userPayload.put("candidates", candidates);

            String systemPrompt = "You are TrustTrace's personalized academic advisor. "
                    + "For each provided course candidate, write a tailored explanation referencing the student's actual "
                    + "skillLevel, learningGoal, interests, completed or incomplete courses, observed missed/overtime sessions, "
                    + "why its difficulty fits, what the learner gains, and prerequisite readiness using ONLY the supplied course metadata. "
                    + "Never invent videoIds, course titles, URLs, or durations. Only return keys present in candidates. "
                    + "Return strictly JSON: {\"items\": {\"<videoId>\": {\"why\": \"1-2 personalized sentences\", "
                    + "\"supportsGoal\": \"short goal/skill tag\", \"prerequisites\": \"concise prerequisite note\"}}}.";

            String content = callGroqJson(systemPrompt, objectMapper.writeValueAsString(userPayload), 0.3);
            JsonNode root = objectMapper.readTree(content);
            JsonNode itemsNode = root.path("items");
            if (!itemsNode.isObject()) {
                throw new IllegalStateException("Groq recommendation output missing items object");
            }

            Map<String, RecommendationInsight> parsed = new HashMap<>();
            for (Map.Entry<String, JsonNode> entry : itemsNode.properties()) {
                String videoId = entry.getKey();
                if (!validVideoIds.contains(videoId)) {
                    continue; // Discard hallucinated video IDs
                }
                JsonNode val = entry.getValue();
                String why = sanitizeText(val.path("why").asText(""));
                String supportsGoal = sanitizeText(val.path("supportsGoal").asText(""));
                String prerequisites = sanitizeText(val.path("prerequisites").asText(""));
                // Validate that Groq wrote a genuine, grounded explanation (no URL hallucinations or empty filler)
                if (why.length() >= 15 && !containsUrl(why) && !containsUrl(supportsGoal) && !containsUrl(prerequisites)) {
                    parsed.put(videoId, new RecommendationInsight(why, supportsGoal, prerequisites));
                }
            }

            if (parsed.isEmpty()) {
                return new RecommendationAiResult(
                        Collections.emptyMap(),
                        false,
                        "Groq returned no valid candidate insights; using transparent rule-based personalization."
                );
            }

            return new RecommendationAiResult(parsed, true, null);
        } catch (ApiException e) {
            log.warn("Groq personalized recommendations unavailable ({}): {}", e.getStatus(), e.getMessage());
            return new RecommendationAiResult(
                    Collections.emptyMap(),
                    false,
                    e.getMessage() + " Showing rule-based personalized recommendations."
            );
        } catch (Exception e) {
            log.warn("Groq personalized recommendations parse/network error: {}", e.getMessage());
            return new RecommendationAiResult(
                    Collections.emptyMap(),
                    false,
                    "AI explanation service was unavailable; showing rule-based personalized recommendations."
            );
        }
    }

    public StudyLabelResult generateStudySessionFocusLabels(
            String learningGoal,
            String skillLevel,
            List<Map<String, Object>> sessionSkeletons) {
        if (sessionSkeletons == null || sessionSkeletons.isEmpty() || apiKey == null || apiKey.isBlank()) {
            return new StudyLabelResult(Collections.emptyMap(), false);
        }

        try {
            Map<String, Object> userPayload = new LinkedHashMap<>();
            userPayload.put("learningGoal", learningGoal);
            userPayload.put("skillLevel", skillLevel);
            userPayload.put("sessions", sessionSkeletons);

            String systemPrompt = "You are TrustTrace's study planner. Given scheduled study session skeletons based on real courses, "
                    + "write a crisp, practical study session title and 1-sentence focusTopic for each sessionOrder. "
                    + "Never invent new courses or change durations; stay strictly grounded in each session's courseTitle and sessionType. "
                    + "Return strictly JSON: {\"sessions\": {\"<sessionOrder>\": {\"title\": \"...\", \"focusTopic\": \"...\"}}}.";

            String content = callGroqJson(systemPrompt, objectMapper.writeValueAsString(userPayload), 0.3);
            JsonNode root = objectMapper.readTree(content);
            JsonNode sessionsNode = root.path("sessions");
            if (!sessionsNode.isObject()) {
                return new StudyLabelResult(Collections.emptyMap(), false);
            }

            Map<Integer, SessionLabel> result = new HashMap<>();
            for (Map.Entry<String, JsonNode> entry : sessionsNode.properties()) {
                try {
                    int order = Integer.parseInt(entry.getKey());
                    String title = sanitizeText(entry.getValue().path("title").asText(""));
                    String focus = sanitizeText(entry.getValue().path("focusTopic").asText(""));
                    if (title.length() >= 3 && !containsUrl(title) && !containsUrl(focus)) {
                        result.put(order, new SessionLabel(title, focus));
                    }
                } catch (NumberFormatException ignored) {
                    // skip non-numeric keys
                }
            }

            return new StudyLabelResult(result, !result.isEmpty());
        } catch (Exception e) {
            log.warn("Groq study session labeling fallback: {}", e.getMessage());
            return new StudyLabelResult(Collections.emptyMap(), false);
        }
    }

    public StudyResponse answerStudyQuestion(StudyRequest request, String savedNotes) {
        ensureApiKeyConfigured();

        try {
            Map<String, Object> context = new LinkedHashMap<>();
            context.put("courseTitle", request.getCourseTitle() != null ? request.getCourseTitle() : "General Engineering");
            context.put("channelTitle", request.getChannelTitle() != null ? request.getChannelTitle() : "");
            context.put("level", request.getLevel() != null ? request.getLevel() : "General");
            if (savedNotes != null && !savedNotes.isBlank()) {
                context.put("studentNotes", savedNotes.length() > 1500 ? savedNotes.substring(0, 1500) : savedNotes);
            }
            context.put("question", request.getQuestion().trim());

            String systemPrompt = "You are TrustTrace Study Companion, an academic tutor powered by Llama 3.1 for computer science and engineering students. "
                    + "Answer the student's question accurately and concisely using the active course context and any student notes provided. "
                    + "Do not invent video URLs or pretend you watched frames not in the metadata. "
                    + "Return strictly a JSON object with keys: "
                    + "\"ref\" (short 1-3 word topic tag), "
                    + "\"body\" (clear 2-4 sentence explanation), "
                    + "\"code\" (optional single-line formula, pseudocode, or complexity takeaway; empty string if not applicable), "
                    + "\"followUps\" (array of 2 short follow-up questions).";

            String content = callGroqJson(systemPrompt, objectMapper.writeValueAsString(context), 0.4);
            JsonNode json = objectMapper.readTree(content);
            String body = json.path("body").asText("").trim();
            if (body.isBlank()) {
                throw new ApiException(502, "AI returned an empty response. Please try again.");
            }

            String ref = json.path("ref").asText("Study Guide").trim();
            String code = json.path("code").asText("").trim();
            List<String> followUps = new ArrayList<>();
            JsonNode followNode = json.path("followUps");
            if (followNode.isArray()) {
                for (JsonNode item : followNode) {
                    String text = item.asText("").trim();
                    if (!text.isBlank() && followUps.size() < 3) {
                        followUps.add(text);
                    }
                }
            }

            return new StudyResponse(ref, body, code.isBlank() ? null : code, followUps, GROQ_MODEL);
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to parse Groq study assistant response: {}", e.getMessage());
            throw new ApiException(502, "AI service returned an invalid response. Please try again.");
        }
    }

    public String explainCourse(CourseExplainRequest request) {
        ensureApiKeyConfigured();

        try {
            Map<String, Object> courseContext = new LinkedHashMap<>();
            courseContext.put("videoId", request.getVideoId());
            courseContext.put("title", request.getTitle());
            courseContext.put("channelTitle", request.getChannelTitle() != null ? request.getChannelTitle() : "");
            courseContext.put("level", request.getLevel() != null ? request.getLevel() : "All Levels");

            String systemPrompt = "You are an academic advisor for college students. "
                    + "Given the YouTube course metadata, write a concise 1-2 sentence explanation (max 30 words) "
                    + "covering what a student will gain and which milestone (exams, interviews, or projects) it fits best. "
                    + "Return strictly JSON: {\"explanation\": \"...\"}.";

            String content = callGroqJson(systemPrompt, objectMapper.writeValueAsString(courseContext), 0.3);
            JsonNode json = objectMapper.readTree(content);
            String explanation = json.path("explanation").asText("").trim();
            if (explanation.isBlank()) {
                throw new ApiException(502, "AI returned an empty course explanation.");
            }
            return explanation;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to parse Groq course explanation: {}", e.getMessage());
            throw new ApiException(502, "AI service returned an invalid response. Please try again.");
        }
    }

    private void ensureApiKeyConfigured() {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ApiException(503, "Groq AI is unavailable because GROQ_API_KEY is not configured on the server.");
        }
    }

    private String callGroqJson(String systemPrompt, String userContent, double temperature) {
        try {
            Map<String, Object> payload = Map.of(
                    "model", GROQ_MODEL,
                    "messages", List.of(
                            Map.of("role", "system", "content", systemPrompt),
                            Map.of("role", "user", "content", userContent)
                    ),
                    "response_format", Map.of("type", "json_object"),
                    "temperature", temperature,
                    "max_tokens", 1200
            );

            String response = restClient.post()
                    .uri(GROQ_API_URL)
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(objectMapper.writeValueAsString(payload))
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(response);
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                throw new ApiException(502, "Groq API returned no choices.");
            }
            String content = stripJsonFences(choices.get(0).path("message").path("content").asText(""));
            if (content.isBlank()) {
                throw new ApiException(502, "Groq API returned blank content.");
            }
            return content;
        } catch (ApiException e) {
            throw e;
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            log.warn("Groq API HTTP {}: {}", status, e.getStatusText());
            if (status == 429) {
                throw new ApiException(429, "Groq AI rate limit reached. Please wait a moment and try again.");
            }
            if (status == 401 || status == 403) {
                throw new ApiException(502, "Groq AI authentication failed. Please check server API key.");
            }
            throw new ApiException(502, "Groq AI service returned an error (" + status + ").");
        } catch (ResourceAccessException e) {
            log.warn("Groq API timeout or connection error: {}", e.getMessage());
            throw new ApiException(504, "Groq AI request timed out. Please try again.");
        } catch (Exception e) {
            log.error("Unexpected Groq API error: {}", e.getMessage());
            throw new ApiException(502, "Failed to communicate with Groq AI.");
        }
    }

    private Map<String, String> generateHeuristicExplanations(List<CourseResult> courses) {
        Map<String, String> reasons = new HashMap<>();
        for (int i = 0; i < courses.size(); i++) {
            CourseResult c = courses.get(i);
            String reason;
            if (i == 0) {
                reason = "Heuristic rank (AI unavailable): Highest-viewed YouTube result matching your query.";
            } else if (i == 1) {
                reason = "Heuristic rank (AI unavailable): Popular full-length tutorial ranked by view count.";
            } else {
                reason = "Heuristic rank (AI unavailable): Ranked by YouTube relevance and duration filter.";
            }
            reasons.put(c.getVideoId(), reason);
        }
        return reasons;
    }

    private String stripJsonFences(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    private String sanitizeText(String value) {
        return value == null ? "" : value.replaceAll("\\s+", " ").trim();
    }

    private boolean containsUrl(String value) {
        if (value == null || value.isBlank()) return false;
        String lower = value.toLowerCase(Locale.ROOT);
        return lower.contains("http://") || lower.contains("https://")
                || lower.contains("youtu.be/") || lower.contains("youtube.com/");
    }
}
