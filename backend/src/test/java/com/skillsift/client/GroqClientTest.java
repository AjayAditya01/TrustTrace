package com.skillsift.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillsift.dto.CourseExplainRequest;
import com.skillsift.dto.CourseResult;
import com.skillsift.dto.StudyRequest;
import com.skillsift.dto.StudyResponse;
import com.skillsift.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GroqClientTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void missingApiKeyMarksHeuristicFallbackTransparentlyAndRejectsStudyChat() {
        GroqClient client = new GroqClient("", RestClient.builder().build(), objectMapper);

        CourseResult cr = new CourseResult("v1", "Title", "Chan", 1000L, 3600L, "t", "Beginner", "English", null, "2025-01-01");
        GroqClient.RankingResult ranking = client.rankAndExplainWithStatus("python", "Beginner", List.of(cr));
        assertFalse(ranking.aiGenerated());
        assertTrue(ranking.reasons().get("v1").contains("Heuristic rank"));

        StudyRequest req = new StudyRequest();
        req.setQuestion("Explain recursion");
        ApiException ex = assertThrows(ApiException.class, () -> client.answerStudyQuestion(req, ""));
        assertEquals(503, ex.getStatus());
    }

    @Test
    void rankAndExplainParsesGroqJsonResponse() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GroqClient client = new GroqClient("test-groq-key", builder.build(), objectMapper);

        String groqResponse = """
                {
                  "choices": [
                    {
                      "message": {
                        "content": "{\\"v1\\": \\"Clear walkthrough of graph traversal for placement prep.\\"}"
                      }
                    }
                  ]
                }
                """;
        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andRespond(withSuccess(groqResponse, MediaType.APPLICATION_JSON));

        CourseResult cr = new CourseResult("v1", "Graphs", "NeetCode", 50000L, 5400L, "t", "Intermediate", "English", null, "2025-01-01");
        GroqClient.RankingResult result = client.rankAndExplainWithStatus("graphs", "Intermediate", List.of(cr));

        server.verify();
        assertTrue(result.aiGenerated());
        assertEquals("Clear walkthrough of graph traversal for placement prep.", result.reasons().get("v1"));
    }

    @Test
    void answerStudyQuestionParsesStructuredResponseAndHandlesRateLimit() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GroqClient client = new GroqClient("test-groq-key", builder.build(), objectMapper);

        String groqResponse = """
                {
                  "choices": [
                    {
                      "message": {
                        "content": "{\\"ref\\":\\"Backprop\\",\\"body\\":\\"Gradients flow backward via chain rule.\\",\\"code\\":\\"dL/dw = dL/dy * dy/dw\\",\\"followUps\\":[\\"Why vanish?\\",\\"Give quiz\\"]}"
                      }
                    }
                  ]
                }
                """;
        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andRespond(withSuccess(groqResponse, MediaType.APPLICATION_JSON));

        StudyRequest req = new StudyRequest();
        req.setCourseTitle("Neural Networks");
        req.setQuestion("Explain backprop");

        StudyResponse response = client.answerStudyQuestion(req, "12:00 - chain rule");
        assertEquals("Backprop", response.getRef());
        assertEquals("Gradients flow backward via chain rule.", response.getBody());
        assertEquals("dL/dw = dL/dy * dy/dw", response.getCode());
        assertEquals(2, response.getFollowUps().size());

        // Now test 429 rate limit
        server.reset();
        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        CourseExplainRequest explainReq = new CourseExplainRequest();
        explainReq.setTitle("Neural Networks");
        ApiException rateEx = assertThrows(ApiException.class, () -> client.explainCourse(explainReq));
        assertEquals(429, rateEx.getStatus());
    }

    @Test
    void generatePersonalizedRecommendationsFiltersHallucinationsAndFallsBackOnError() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GroqClient client = new GroqClient("test-groq-key", builder.build(), objectMapper);

        String groqResponse = """
                {
                  "choices": [
                    {
                      "message": {
                        "content": "{\\"items\\":{\\"rfscVS0vtbw\\":{\\"why\\":\\"Matches your Python backend goal.\\",\\"supportsGoal\\":\\"Backend development\\",\\"prerequisites\\":\\"None\\"},\\"fake_hallucinated_id\\":{\\"why\\":\\"Should be discarded.\\",\\"supportsGoal\\":\\"Fake\\",\\"prerequisites\\":\\"None\\"}}}"
                      }
                    }
                  ]
                }
                """;
        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andRespond(withSuccess(groqResponse, MediaType.APPLICATION_JSON));

        Map<String, Object> ctx = Map.of("learningGoal", "Python backend", "skillLevel", "Beginner");
        List<Map<String, Object>> candidates = List.of(Map.of("videoId", "rfscVS0vtbw", "title", "Python Full Course"));

        GroqClient.RecommendationAiResult result = client.generatePersonalizedRecommendations(ctx, candidates);
        server.verify();
        assertTrue(result.aiGenerated());
        assertTrue(result.insights().containsKey("rfscVS0vtbw"));
        assertFalse(result.insights().containsKey("fake_hallucinated_id"));
        assertNull(result.fallbackReason());

        // Malformed / server error triggers transparent rule-based fallback
        server.reset();
        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        GroqClient.RecommendationAiResult fallback = client.generatePersonalizedRecommendations(ctx, candidates);
        assertFalse(fallback.aiGenerated());
        assertTrue(fallback.insights().isEmpty());
        assertNotNull(fallback.fallbackReason());
    }

    @Test
    void generateStudySessionFocusLabelsParsesLabelsAndHandlesFailure() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GroqClient client = new GroqClient("test-groq-key", builder.build(), objectMapper);

        String groqResponse = """
                {
                  "choices": [
                    {
                      "message": {
                        "content": "{\\"sessions\\":{\\"1\\":{\\"title\\":\\"Python Foundations\\",\\"focusTopic\\":\\"Learn variables, loops, and functions.\\"}}}"
                      }
                    }
                  ]
                }
                """;
        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andRespond(withSuccess(groqResponse, MediaType.APPLICATION_JSON));

        GroqClient.StudyLabelResult ok = client.generateStudySessionFocusLabels(
                "Learn Python",
                "Beginner",
                List.of(Map.of("sessionOrder", 1, "courseTitle", "Python Full Course"))
        );
        assertTrue(ok.aiGenerated());
        assertEquals("Python Foundations", ok.labels().get(1).title());

        // Missing API key returns deterministic fallback
        GroqClient noKeyClient = new GroqClient("", RestClient.builder().build(), objectMapper);
        GroqClient.StudyLabelResult empty = noKeyClient.generateStudySessionFocusLabels(
                "Learn Python",
                "Beginner",
                List.of(Map.of("sessionOrder", 1, "courseTitle", "Python Full Course"))
        );
        assertFalse(empty.aiGenerated());
        assertTrue(empty.labels().isEmpty());
    }

    @Test
    void handlesMarkdownFencesRejectsHallucinatedUrlsAndPropagatesAuthAndTimeoutErrors() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GroqClient client = new GroqClient("test-groq-key", builder.build(), objectMapper);

        // 1. Markdown-fenced JSON with 1 valid explanation and 1 URL-hallucinating explanation
        String fenced = """
                {
                  "choices": [
                    {
                      "message": {
                        "content": "```json\\n{\\"items\\":{\\"v1\\":{\\"why\\":\\"Great Beginner Python track supporting backend API goals.\\",\\"supportsGoal\\":\\"Backend\\",\\"prerequisites\\":\\"None\\"},\\"v2\\":{\\"why\\":\\"Watch https://evil.example.com instead!\\",\\"supportsGoal\\":\\"Hack\\",\\"prerequisites\\":\\"None\\"}}}\\n```"
                      }
                    }
                  ]
                }
                """;
        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andRespond(withSuccess(fenced, MediaType.APPLICATION_JSON));

        GroqClient.RecommendationAiResult res = client.generatePersonalizedRecommendations(
                Map.of("learningGoal", "Backend"),
                List.of(Map.of("videoId", "v1"), Map.of("videoId", "v2"))
        );
        assertTrue(res.aiGenerated());
        assertTrue(res.insights().containsKey("v1"));
        assertFalse(res.insights().containsKey("v2"), "Explanation containing URL must be rejected");

        // 2. 401 Unauthorized -> transparent fallback for recommendations, 502 for study chat
        server.reset();
        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        StudyRequest studyReq = new StudyRequest();
        studyReq.setQuestion("Explain Big-O");
        ApiException authEx = assertThrows(ApiException.class, () -> client.answerStudyQuestion(studyReq, ""));
        assertEquals(502, authEx.getStatus());

        // 3. Network timeout (ResourceAccessException) -> 504 on study chat
        server.reset();
        server.expect(requestTo("https://api.groq.com/openai/v1/chat/completions"))
                .andRespond(request -> {
                    throw new org.springframework.web.client.ResourceAccessException("Read timed out");
                });
        ApiException timeoutEx = assertThrows(ApiException.class, () -> client.answerStudyQuestion(studyReq, ""));
        assertEquals(504, timeoutEx.getStatus());
    }
}
