package com.skillsift.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillsift.dto.CourseResult;
import com.skillsift.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class YouTubeClientTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void missingApiKeyThrows503InsteadOfReturningDummyData() {
        YouTubeClient client = new YouTubeClient("", RestClient.builder().build(), objectMapper);
        ApiException ex = assertThrows(ApiException.class,
                () -> client.searchCourses("python", "Beginner", "en"));
        assertEquals(503, ex.getStatus());
    }

    @Test
    void searchCoursesDecodesHtmlFiltersShortsAndKeepsFullCourses() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://www.googleapis.com/youtube/v3");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        YouTubeClient client = new YouTubeClient("test-yt-key", builder.build(), objectMapper);

        String searchJson = """
                {
                  "items": [
                    {
                      "id": { "videoId": "long1" },
                      "snippet": {
                        "title": "Python &amp; Algorithms Full Course",
                        "channelTitle": "freeCodeCamp.org",
                        "publishedAt": "2025-05-01T00:00:00Z",
                        "thumbnails": { "high": { "url": "https://i.ytimg.com/vi/long1/hqdefault.jpg" } }
                      }
                    },
                    {
                      "id": { "videoId": "short1" },
                      "snippet": {
                        "title": "Python trick #shorts",
                        "channelTitle": "QuickDev",
                        "publishedAt": "2025-05-02T00:00:00Z",
                        "thumbnails": { "medium": { "url": "https://i.ytimg.com/vi/short1/mqdefault.jpg" } }
                      }
                    }
                  ]
                }
                """;

        String detailsJson = """
                {
                  "items": [
                    {
                      "id": "long1",
                      "contentDetails": { "duration": "PT2H30M0S" },
                      "statistics": { "viewCount": "250000" }
                    },
                    {
                      "id": "short1",
                      "contentDetails": { "duration": "PT45S" },
                      "statistics": { "viewCount": "999999" }
                    }
                  ]
                }
                """;

        server.expect(requestTo(startsWith("https://www.googleapis.com/youtube/v3/search")))
                .andRespond(withSuccess(searchJson, MediaType.APPLICATION_JSON));
        server.expect(requestTo(startsWith("https://www.googleapis.com/youtube/v3/videos")))
                .andRespond(withSuccess(detailsJson, MediaType.APPLICATION_JSON));

        List<CourseResult> results = client.searchCourses("python", "All", "en");

        server.verify();
        assertEquals(1, results.size());
        assertEquals("long1", results.get(0).getVideoId());
        assertEquals("Python & Algorithms Full Course", results.get(0).getTitle());
        assertEquals(9000L, results.get(0).getDurationSeconds());
        assertEquals(250000L, results.get(0).getViews());
    }

    @Test
    void quotaExceededReturns429() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://www.googleapis.com/youtube/v3");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        YouTubeClient client = new YouTubeClient("test-yt-key", builder.build(), objectMapper);

        String quotaBody = """
                {"error":{"code":403,"errors":[{"reason":"quotaExceeded"}]}}
                """;
        server.expect(requestTo(startsWith("https://www.googleapis.com/youtube/v3/search")))
                .andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON).body(quotaBody));

        ApiException ex = assertThrows(ApiException.class,
                () -> client.searchCourses("java", "Beginner", "en"));
        assertEquals(429, ex.getStatus());
    }

    @Test
    void retainsCourseWithMissingDurationMetadataAndRejectsInvalidQueryAndAuthFailure() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://www.googleapis.com/youtube/v3");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        YouTubeClient client = new YouTubeClient("test-yt-key", builder.build(), objectMapper);

        // Blank query rejected with 400
        ApiException emptyEx = assertThrows(ApiException.class, () -> client.searchCourses("   ", "All", "en"));
        assertEquals(400, emptyEx.getStatus());

        // Course with missing duration field should NOT be dropped as a Short
        String searchJson = """
                {
                  "items": [
                    {
                      "id": { "videoId": "nodur1" },
                      "snippet": {
                        "title": "System Design Fundamentals",
                        "channelTitle": "TechChannel",
                        "publishedAt": "2025-06-01T00:00:00Z",
                        "thumbnails": { "default": { "url": "https://i.ytimg.com/vi/nodur1/default.jpg" } }
                      }
                    }
                  ]
                }
                """;
        String detailsJson = """
                {
                  "items": [
                    {
                      "id": "nodur1",
                      "contentDetails": {},
                      "statistics": { "viewCount": "12000" }
                    }
                  ]
                }
                """;
        server.expect(requestTo(startsWith("https://www.googleapis.com/youtube/v3/search")))
                .andRespond(withSuccess(searchJson, MediaType.APPLICATION_JSON));
        server.expect(requestTo(startsWith("https://www.googleapis.com/youtube/v3/videos")))
                .andRespond(withSuccess(detailsJson, MediaType.APPLICATION_JSON));

        List<CourseResult> res = client.searchCourses("system design", "Intermediate", "en");
        assertEquals(1, res.size());
        assertNull(res.get(0).getDurationSeconds());

        // 401 Invalid API key -> 502 error without exposing key
        server.reset();
        server.expect(requestTo(startsWith("https://www.googleapis.com/youtube/v3/search")))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        ApiException invalidKeyEx = assertThrows(ApiException.class,
                () -> client.searchCourses("system design", "All", "en"));
        assertEquals(502, invalidKeyEx.getStatus());
        assertFalse(invalidKeyEx.getMessage().contains("test-yt-key"));
    }
}
