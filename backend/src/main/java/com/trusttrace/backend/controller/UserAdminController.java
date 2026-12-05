package com.trusttrace.backend.controller;

import com.trusttrace.backend.dto.AuthDtos.UpdateUserRoleStatusRequest;
import com.trusttrace.backend.dto.AuthDtos.UserProfileDto;
import com.trusttrace.backend.service.UserService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserAdminController {

    private final UserService userService;

    public UserAdminController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ResponseEntity<List<UserProfileDto>> listUsers() {
        return ResponseEntity.ok(userService.listAllUsers());
    }

    @PatchMapping("/{publicId}")
    public ResponseEntity<UserProfileDto> updateUser(
            @PathVariable String publicId,
            @RequestBody UpdateUserRoleStatusRequest request
    ) {
        return ResponseEntity.ok(userService.updateUser(publicId, request));
    }
}
