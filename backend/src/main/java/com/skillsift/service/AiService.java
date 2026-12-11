package com.skillsift.service;

import com.skillsift.client.GroqClient;
import com.skillsift.dto.CourseExplainRequest;
import com.skillsift.dto.CourseExplainResponse;
import com.skillsift.dto.StudyRequest;
import com.skillsift.dto.StudyResponse;
import com.skillsift.exception.ApiException;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AiService {

    private static final int MAX_REQUESTS_PER_MINUTE = 20;
    private static final long WINDOW_MS = 60_000L;

    private final GroqClient groqClient;
    private final ProfileService profileService;
    private final Map<String, Deque<Long>> userRequestTimestamps = new ConcurrentHashMap<>();

    public AiService(GroqClient groqClient, ProfileService profileService) {
        this.groqClient = groqClient;
        this.profileService = profileService;
    }

    public StudyResponse askStudyAssistant(String email, StudyRequest request) {
        enforceRateLimit(email);

        String savedNotes = "";
        if (request.getVideoId() != null && !request.getVideoId().isBlank()) {
            savedNotes = profileService.getVideoNote(email, request.getVideoId());
        }

        return groqClient.answerStudyQuestion(request, savedNotes);
    }

    public CourseExplainResponse explainCourse(String email, CourseExplainRequest request) {
        enforceRateLimit(email);
        String explanation = groqClient.explainCourse(request);
        return new CourseExplainResponse(request.getVideoId(), explanation, true);
    }

    private void enforceRateLimit(String email) {
        long now = System.currentTimeMillis();
        Deque<Long> timestamps = userRequestTimestamps.computeIfAbsent(email, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > WINDOW_MS) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= MAX_REQUESTS_PER_MINUTE) {
                throw new ApiException(429, "AI request limit reached. Please wait a minute before trying again.");
            }
            timestamps.addLast(now);
        }
    }
}
