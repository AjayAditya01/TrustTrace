package com.skillsift.controller;

import com.skillsift.dto.RecommendationsResponseDto;
import com.skillsift.service.RecommendationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @GetMapping
    public ResponseEntity<RecommendationsResponseDto> getRecommendations(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(name = "refresh", defaultValue = "false") boolean refresh) {
        return ResponseEntity.ok(recommendationService.getRecommendations(userDetails.getUsername(), refresh));
    }

    @PostMapping("/refresh")
    public ResponseEntity<RecommendationsResponseDto> refreshRecommendations(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(recommendationService.getRecommendations(userDetails.getUsername(), true));
    }
}
