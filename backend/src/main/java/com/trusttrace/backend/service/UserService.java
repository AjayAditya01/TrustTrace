package com.trusttrace.backend.service;

import com.trusttrace.backend.dto.AuthDtos.UpdateUserRoleStatusRequest;
import com.trusttrace.backend.dto.AuthDtos.UserProfileDto;
import com.trusttrace.backend.entity.AccountStatus;
import com.trusttrace.backend.entity.Role;
import com.trusttrace.backend.entity.UserAccount;
import com.trusttrace.backend.exception.ApiException;
import com.trusttrace.backend.repository.UserAccountRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserAccountRepository userAccountRepository;
    private final DtoMapperService mapper;

    public UserService(UserAccountRepository userAccountRepository, DtoMapperService mapper) {
        this.userAccountRepository = userAccountRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<UserProfileDto> listAllUsers() {
        return userAccountRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"))
                .stream()
                .map(mapper::toUserDto)
                .toList();
    }

    @Transactional
    public UserProfileDto updateUser(String publicId, UpdateUserRoleStatusRequest request) {
        UserAccount user = userAccountRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found."));

        if (request.role() != null && !request.role().isBlank()) {
            try {
                user.setRole(Role.valueOf(request.role().trim().toUpperCase()));
            } catch (IllegalArgumentException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ROLE", "Role must be USER or ADMIN.");
            }
        }
        if (request.status() != null && !request.status().isBlank()) {
            try {
                user.setStatus(AccountStatus.valueOf(request.status().trim().toUpperCase()));
            } catch (IllegalArgumentException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATUS", "Status must be ACTIVE or DISABLED.");
            }
        }
        return mapper.toUserDto(userAccountRepository.save(user));
    }
}
