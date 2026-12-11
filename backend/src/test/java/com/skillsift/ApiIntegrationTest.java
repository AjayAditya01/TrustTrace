package com.skillsift;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillsift.client.GroqClient;
import com.skillsift.client.YouTubeClient;
import com.skillsift.dto.CourseExplainRequest;
import com.skillsift.dto.CourseResult;
import com.skillsift.dto.StudyRequest;
import com.skillsift.dto.StudyResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class ApiIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private YouTubeClient youTubeClient;

    @MockitoBean
    private GroqClient groqClient;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    private String registerAndGetToken(String name, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", name,
                                "education", "B.Tech CS",
                                "college", "State University",
                                "email", email,
                                "password", "password123"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    @Test
    void unauthenticatedAndInvalidTokensReturn401Json() throws Exception {
        mockMvc.perform(get("/api/playlists"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/profile")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(post("/api/ai/study")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"help\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void authLoginAndInvalidCredentials() throws Exception {
        String email = "authflow-" + System.nanoTime() + "@test.edu";
        registerAndGetToken("Auth User", email);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email.toUpperCase(),
                                "password", "password123"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.email").value(email));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "wrongpass"
                        ))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fullUserIsolationPlaylistsHistoryNotesProfileAndAiWorkflow() throws Exception {
        long suffix = System.nanoTime();
        String tokenA = registerAndGetToken("User A", "usera-" + suffix + "@test.edu");
        String tokenB = registerAndGetToken("User B", "userb-" + suffix + "@test.edu");

        // 1. User A creates a playlist & adds an item
        MvcResult createPlRes = mockMvc.perform(post("/api/playlists")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Distributed Systems\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Distributed Systems"))
                .andReturn();
        long playlistAId = objectMapper.readTree(createPlRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult addItemRes = mockMvc.perform(post("/api/playlists/" + playlistAId + "/items")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "videoId", "raft123",
                                "title", "Raft Consensus Explained",
                                "thumbnailUrl", "https://i.ytimg.com/vi/raft123/hqdefault.jpg",
                                "channelTitle", "MIT 6.824"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long itemAId = objectMapper.readTree(addItemRes.getResponse().getContentAsString()).get("id").asLong();

        // 2. User B creates their own playlist, then tries to access/modify User A's playlist & item (IDOR check)
        MvcResult createPlBRes = mockMvc.perform(post("/api/playlists")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"User B List\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long playlistBId = objectMapper.readTree(createPlBRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/playlists/" + playlistAId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/playlists/" + playlistAId)
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hijacked\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/playlists/" + playlistAId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        // Cross-playlist IDOR check: User B tries deleting User A's item using User B's playlist
        mockMvc.perform(delete("/api/playlists/" + playlistBId + "/items/" + itemAId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // 3. User A renames playlist, watches video, marks complete, saves & reads note
        mockMvc.perform(put("/api/playlists/" + playlistAId)
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"MIT Distributed Systems\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("MIT Distributed Systems"));

        mockMvc.perform(post("/api/history")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "videoId", "raft123",
                                "title", "Raft Consensus Explained",
                                "thumbnailUrl", "https://i.ytimg.com/vi/raft123/hqdefault.jpg",
                                "channelTitle", "MIT 6.824"
                        ))))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/history/raft123/complete")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true));

        mockMvc.perform(post("/api/profile/notes/raft123")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"noteContent\":\"14:20 - Leader election term increment\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/profile/notes/raft123")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noteContent").value("14:20 - Leader election term increment"));

        // User B must NOT see User A's note or history
        mockMvc.perform(get("/api/profile/notes/raft123")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noteContent").value(""));

        mockMvc.perform(get("/api/history")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // 4. Profile stats & update
        mockMvc.perform(get("/api/profile")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playlistCount").value(1))
                .andExpect(jsonPath("$.historyCount").value(1));

        mockMvc.perform(put("/api/profile")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "User A Updated",
                                "education", "M.Tech Distributed Systems",
                                "college", "IISc"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("User A Updated"))
                .andExpect(jsonPath("$.college").value("IISc"));

        // 5. AI endpoints with mocked GroqClient
        when(groqClient.answerStudyQuestion(any(StudyRequest.class), contains("Leader election")))
                .thenReturn(new StudyResponse("Raft Terms", "Terms act as logical clocks.", "term += 1", List.of("What is split vote?"), "llama-3.1-8b-instant"));

        mockMvc.perform(post("/api/ai/study")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "videoId", "raft123",
                                "courseTitle", "Raft Consensus Explained",
                                "question", "Explain term numbers"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ref").value("Raft Terms"))
                .andExpect(jsonPath("$.body").value("Terms act as logical clocks."));

        when(groqClient.explainCourse(any(CourseExplainRequest.class)))
                .thenReturn("Covers consensus safety and log replication in depth.");

        mockMvc.perform(post("/api/ai/explain")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "videoId", "raft123",
                                "title", "Raft Consensus Explained"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiGenerated").value(true));

        // 6. Search endpoint validation & mocked YouTube + Groq
        mockMvc.perform(get("/api/search").param("q", "   "))
                .andExpect(status().isBadRequest());

        CourseResult mockCourse = new CourseResult("yt99", "Spring Boot Security", "Amigoscode", 120000L, 7200L, "thumb", "Intermediate", "English", null, "2025-09-01");
        when(youTubeClient.searchCourses("spring security", "intermediate", "en")).thenReturn(List.of(mockCourse));
        when(groqClient.rankAndExplainWithStatus(eq("spring security"), eq("intermediate"), anyList()))
                .thenReturn(new GroqClient.RankingResult(Map.of("yt99", "Strong JWT filter walkthrough."), true));

        mockMvc.perform(get("/api/search")
                        .param("q", "Spring Security")
                        .param("level", "Intermediate")
                        .param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].videoId").value("yt99"))
                .andExpect(jsonPath("$[0].aiReason").value("Strong JWT filter walkthrough."))
                .andExpect(jsonPath("$[0].aiGenerated").value(true));

        // 7. Cleanup delete note & playlist
        mockMvc.perform(delete("/api/profile/notes/raft123")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/playlists/" + playlistAId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNoContent());
    }

    @Test
    void preferencesRecommendationsAndStudyPlanLifecycleAndOwnership() throws Exception {
        long suffix = System.nanoTime();
        String tokenA = registerAndGetToken("Planner A", "plana-" + suffix + "@test.edu");
        String tokenB = registerAndGetToken("Planner B", "planb-" + suffix + "@test.edu");

        // Unauthenticated checks return 401
        mockMvc.perform(get("/api/recommendations")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/study-plans/timeline")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/profile/preferences")).andExpect(status().isUnauthorized());

        // 1. Update learning preferences
        mockMvc.perform(put("/api/profile/preferences")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "interests", "Python, APIs",
                                "skills", "Loops, Functions",
                                "skillLevel", "Beginner",
                                "learningGoal", "Build backend services",
                                "preferredDuration", "medium",
                                "dailyStudyMinutes", 45,
                                "preferredStudyDays", "MON,TUE,WED,THU,FRI"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyStudyMinutes").value(45))
                .andExpect(jsonPath("$.learningGoal").value("Build backend services"));

        // 2. Personalized recommendations (mock Groq fallback cleanly)
        when(groqClient.generatePersonalizedRecommendations(anyMap(), anyList()))
                .thenReturn(new GroqClient.RecommendationAiResult(Map.of(), false, "Test rule-based mode"));
        mockMvc.perform(get("/api/recommendations")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories").isArray())
                .andExpect(jsonPath("$.categories[0].courses").isArray());

        // 3. Create study plan
        when(groqClient.generateStudySessionFocusLabels(anyString(), anyString(), anyList()))
                .thenReturn(new GroqClient.StudyLabelResult(Map.of(), false));

        String futureStart = java.time.LocalDate.now().toString();
        String futureTarget = java.time.LocalDate.now().plusDays(14).toString();

        MvcResult createPlanRes = mockMvc.perform(post("/api/study-plans")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Python Sprint",
                                "learningGoal", "Build backend services",
                                "skillLevel", "Beginner",
                                "dailyMinutes", 45,
                                "preferredDays", "MON,TUE,WED,THU,FRI",
                                "startDate", futureStart,
                                "targetDate", futureTarget,
                                "courses", List.of(Map.of(
                                        "videoId", "rfscVS0vtbw",
                                        "title", "Python Full Course",
                                        "channelTitle", "freeCodeCamp.org",
                                        "durationSeconds", 5400
                                ))
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Python Sprint"))
                .andExpect(jsonPath("$.sessions").isArray())
                .andReturn();

        JsonNode createdPlan = objectMapper.readTree(createPlanRes.getResponse().getContentAsString());
        long planId = createdPlan.get("id").asLong();
        long firstSessionId = createdPlan.get("sessions").get(0).get("id").asLong();

        // 4. Cross-user ownership checks (User B gets 403 on User A's plan and sessions)
        mockMvc.perform(get("/api/study-plans/" + planId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/study-plans/" + planId + "/sessions/" + firstSessionId + "/complete")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actualMinutes\":30}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/study-plans/" + planId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        // 5. Complete session, rebalance, skip, and read timeline as User A
        mockMvc.perform(put("/api/study-plans/" + planId + "/sessions/" + firstSessionId + "/complete")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actualMinutes\":40}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessions[0].status").value("COMPLETED"));

        mockMvc.perform(get("/api/study-plans/timeline")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedCount").value(1));

        mockMvc.perform(put("/api/study-plans/" + planId + "/rebalance")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lighterPace\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyMinutes").value(34));

        // Delete plan
        mockMvc.perform(delete("/api/study-plans/" + planId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNoContent());
    }

    @Test
    void changingLearningGoalViaApiImmediatelyUpdatesRecommendationsAndPersistsState() throws Exception {
        long suffix = System.nanoTime();
        String token = registerAndGetToken("Adaptive User", "adapt-" + suffix + "@test.edu");

        when(groqClient.generatePersonalizedRecommendations(anyMap(), anyList()))
                .thenReturn(new GroqClient.RecommendationAiResult(Map.of(), false, "Rule-based fallback"));

        // 1. Start with Web Development goal
        mockMvc.perform(put("/api/profile/preferences")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "interests", "React, JavaScript",
                                "skills", "HTML, CSS",
                                "skillLevel", "Beginner",
                                "learningGoal", "Full Stack Web Development",
                                "preferredDuration", "medium",
                                "dailyStudyMinutes", 60,
                                "preferredStudyDays", "MON,TUE,WED,THU,FRI"
                        ))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/recommendations")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileSummary").value(org.hamcrest.Matchers.containsString("Full Stack Web Development")));

        // 2. Switch goal to Machine Learning -> cached web recommendations must invalidate automatically
        mockMvc.perform(put("/api/profile/preferences")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "interests", "Machine Learning, Python, Neural Networks",
                                "skills", "Python",
                                "skillLevel", "Intermediate",
                                "learningGoal", "Machine Learning Engineering",
                                "preferredDuration", "medium",
                                "dailyStudyMinutes", 45,
                                "preferredStudyDays", "MON,TUE,WED,THU,FRI"
                        ))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/recommendations")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileSummary").value(org.hamcrest.Matchers.containsString("Machine Learning Engineering")));
    }
}
