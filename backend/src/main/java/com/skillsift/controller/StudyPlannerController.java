package com.skillsift.controller;

import com.skillsift.dto.SessionActionDtos;
import com.skillsift.dto.StudyPlanCreateRequest;
import com.skillsift.dto.StudyPlanRebalanceRequest;
import com.skillsift.dto.StudyTimelineDto;
import com.skillsift.model.StudyPlan;
import com.skillsift.service.StudyPlannerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/study-plans")
public class StudyPlannerController {

    private final StudyPlannerService studyPlannerService;

    public StudyPlannerController(StudyPlannerService studyPlannerService) {
        this.studyPlannerService = studyPlannerService;
    }

    @GetMapping
    public ResponseEntity<List<StudyPlan>> getPlans(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(studyPlannerService.getPlans(userDetails.getUsername()));
    }

    @GetMapping("/timeline")
    public ResponseEntity<StudyTimelineDto> getTimeline(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(studyPlannerService.getTimeline(userDetails.getUsername()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<StudyPlan> getPlan(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long id) {
        return ResponseEntity.ok(studyPlannerService.getPlan(userDetails.getUsername(), id));
    }

    @PostMapping
    public ResponseEntity<StudyPlan> createPlan(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody StudyPlanCreateRequest request) {
        StudyPlan created = studyPlannerService.createPlan(userDetails.getUsername(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}/rebalance")
    public ResponseEntity<StudyPlan> rebalancePlan(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long id,
            @Valid @RequestBody StudyPlanRebalanceRequest request) {
        return ResponseEntity.ok(studyPlannerService.rebalancePlan(userDetails.getUsername(), id, request));
    }

    @PutMapping("/{planId}/sessions/{sessionId}/complete")
    public ResponseEntity<StudyPlan> completeSession(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long planId,
            @PathVariable Long sessionId,
            @Valid @RequestBody(required = false) SessionActionDtos.CompleteRequest body) {
        Integer actualMinutes = body != null ? body.getActualMinutes() : null;
        return ResponseEntity.ok(studyPlannerService.completeSession(userDetails.getUsername(), planId, sessionId, actualMinutes));
    }

    @PutMapping("/{planId}/sessions/{sessionId}/reschedule")
    public ResponseEntity<StudyPlan> rescheduleSession(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long planId,
            @PathVariable Long sessionId,
            @Valid @RequestBody SessionActionDtos.RescheduleRequest body) {
        return ResponseEntity.ok(studyPlannerService.rescheduleSession(userDetails.getUsername(), planId, sessionId, body.getScheduledDate()));
    }

    @PutMapping("/{planId}/sessions/{sessionId}/skip")
    public ResponseEntity<StudyPlan> skipSession(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long planId,
            @PathVariable Long sessionId) {
        return ResponseEntity.ok(studyPlannerService.skipSession(userDetails.getUsername(), planId, sessionId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePlan(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long id) {
        studyPlannerService.deletePlan(userDetails.getUsername(), id);
        return ResponseEntity.noContent().build();
    }
}
