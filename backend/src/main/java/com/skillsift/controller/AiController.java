package com.skillsift.controller;

import com.skillsift.dto.CourseExplainRequest;
import com.skillsift.dto.CourseExplainResponse;
import com.skillsift.dto.StudyRequest;
import com.skillsift.dto.StudyResponse;
import com.skillsift.service.AiService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiService aiService;

    public AiController(AiService aiService) {
        this.aiService = aiService;
    }

    @PostMapping("/study")
    public ResponseEntity<StudyResponse> askStudyAssistant(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody StudyRequest request) {
        return ResponseEntity.ok(aiService.askStudyAssistant(userDetails.getUsername(), request));
    }

    @PostMapping("/explain")
    public ResponseEntity<CourseExplainResponse> explainCourse(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody CourseExplainRequest request) {
        return ResponseEntity.ok(aiService.explainCourse(userDetails.getUsername(), request));
    }
}
